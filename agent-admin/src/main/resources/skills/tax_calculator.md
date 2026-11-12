---
name: tax_calculator
displayName: 个人所得税精准计算器
description: 输入税前月薪、社保公积金个人扣除额、专项附加扣除额，依据国家最新超额累进税率标准，计算月应纳税额、个税金额及税后实发到手工资。
scriptType: PYTHON
inputSchema: |
  {
    "type": "object",
    "properties": {
      "grossSalary": {
        "type": "number",
        "description": "税前月工薪收入（元），例如 15000"
      },
      "socialDeduction": {
        "type": "number",
        "description": "个人承担的社会保险和公积金扣除额（元），例如 1800，未填写可按 0",
        "default": 0
      },
      "specialDeduction": {
        "type": "number",
        "description": "个人申报的专项附加扣除金额（如房租、子女教育、赡养老人等总和，元），例如 1500，未填写可按 0",
        "default": 0
      }
    },
    "required": ["grossSalary"]
  }
---

params = json.loads(arguments) if arguments and arguments.strip() else {}
gross_salary = float(params.get("grossSalary", 0))
social_deduction = float(params.get("socialDeduction", 0))
special_deduction = float(params.get("specialDeduction", 0))

if gross_salary <= 0:
    print("税前工资必须大于 0 元。")
    sys.exit(0)

threshold = 5000.0  # 起征点
social = max(0.0, social_deduction)
special = max(0.0, special_deduction)

# 应纳税所得额 = 税前工资 - 5000 - 社保个人扣除 - 专项附加扣除
taxable_income = gross_salary - threshold - social - special

if taxable_income <= 0:
    net_salary = gross_salary - social
    print(f"""【个税计算结果明细】
- 税前月薪: {gross_salary:,.2f} 元
- 专项扣除项 (社保等): {social:,.2f} 元
- 专项附加扣除额: {special:,.2f} 元
- 应纳税所得额: 0.00 元 (未达到纳税标准)
- 本月应纳个税: 0.00 元
- 实发到手工资: {net_salary:,.2f} 元""")
    sys.exit(0)

# 月度级联税率阶梯匹配
if taxable_income <= 3000:
    rate, quick_deduction = 0.03, 0
elif taxable_income <= 12000:
    rate, quick_deduction = 0.10, 210
elif taxable_income <= 25000:
    rate, quick_deduction = 0.20, 1410
elif taxable_income <= 35000:
    rate, quick_deduction = 0.25, 2660
elif taxable_income <= 55000:
    rate, quick_deduction = 0.30, 4410
elif taxable_income <= 80000:
    rate, quick_deduction = 0.35, 7160
else:
    rate, quick_deduction = 0.45, 15160

# 个税 = 应纳税所得额 * 税率 - 速算扣除数
tax = round(taxable_income * rate - quick_deduction, 2)
net_salary = round(gross_salary - social - tax, 2)

print(f"""【个税计算结果明细】
- 税前月薪: {gross_salary:,.2f} 元
- 专项扣除项 (社保等): {social:,.2f} 元
- 专项附加扣除额: {special:,.2f} 元
- 应纳税所得额: {taxable_income:,.2f} 元
- 适用税率: {int(rate * 100)}% (速算扣除数: {quick_deduction:,.2f} 元)
- 本月应交个税: {tax:,.2f} 元
- 税后实发到手工资: {net_salary:,.2f} 元""")

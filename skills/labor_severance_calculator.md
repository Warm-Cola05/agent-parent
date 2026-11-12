---
name: labor_severance_calculator
displayName: 离职补偿与双倍赔偿金核算器 (N/N+1/2N)
description: 输入月薪、工作月数、当地社平工资、是否违法解除与是否加代通知金，依据《劳动合同法》第47/40/87条精准测算经济补偿金(N)、违法解除双倍赔偿金(2N)或N+1明细。
scriptType: PYTHON
inputSchema: |
  {
    "type": "object",
    "properties": {
      "monthlySalary": {
        "type": "number",
        "description": "劳动者离职前12个月的平均月应发工资（元），例如 12000"
      },
      "serviceMonths": {
        "type": "integer",
        "description": "在用人单位的累计工作月数，例如 15 代表 1 年 3 个月"
      },
      "cityAverageSalary": {
        "type": "number",
        "description": "可选，用人单位所在地上一年度职工月平均工资（社平工资，元）。超过 3 倍社平将触发封顶限制",
        "default": 0
      },
      "isEmployerUnlawful": {
        "type": "boolean",
        "description": "是否为单位违法解除劳动合同。true 时按 2N 双倍赔偿金核算，false 时按 N 经济补偿金核算",
        "default": false
      },
      "hasNPlusOne": {
        "type": "boolean",
        "description": "是否包含未提前30天书面通知的代通知金（+1）。true 时额外加 1 个月工资",
        "default": false
      }
    },
    "required": ["monthlySalary", "serviceMonths"]
  }
---

params = json.loads(arguments) if arguments and arguments.strip() else {}
monthly_salary = float(params.get("monthlySalary", 0))
service_months = int(params.get("serviceMonths", 0))
city_avg_salary = float(params.get("cityAverageSalary", 0)) if params.get("cityAverageSalary") is not None else 0.0
is_unlawful = bool(params.get("isEmployerUnlawful", False))
has_n_plus_one = bool(params.get("hasNPlusOne", False))

if monthly_salary <= 0 or service_months <= 0:
    print("输入的月均工资和工作月数必须大于 0。")
    sys.exit(0)

# 1. 计算折算年限（N值）
# 劳动合同法第47条：每满1年支付1个月；6个月以上不满1年按1年计；不满6个月按半个月计。
n_val = float(service_months // 12)
rem_months = service_months % 12
if rem_months >= 6:
    n_val += 1.0
elif rem_months > 0:
    n_val += 0.5

base_salary = monthly_salary
cap_tip = "未触发封顶上限限制。"

# 2. 检查是否触发三倍社平封顶限制
if city_avg_salary > 0:
    three_times = city_avg_salary * 3.0
    if base_salary > three_times:
        base_salary = three_times
        cap_tip = f"已触发封顶！劳动者月均工资超过当地社平三倍，按封顶上限 {three_times:,.2f} 元计算。"
        # 封顶时，支付年限最高不超过 12 年
        if n_val > 12.0:
            n_val = 12.0
            cap_tip += " 并且补偿年限按最高 12 年上限封顶计算。"

# 3. 计算 N 的基本补偿金额
n_amount = round(base_salary * n_val, 2)

# 4. 根据是否违法解除区分赔偿金 (2N) 或补偿金 (N)
if is_unlawful:
    compensation = round(n_amount * 2.0, 2)
    type_desc = f"用人单位违法解除，按双倍赔偿金 (2N) 标准计算，公式：N 的补偿 ({n_amount:,.2f}) * 2"
else:
    compensation = n_amount
    type_desc = "正常解除/裁员，按经济补偿金 (N) 标准计算。"

# 5. 检查是否包含代通知金 (N+1)
plus_one_amount = 0.0
total_compensation = compensation
if has_n_plus_one:
    plus_one_amount = round(monthly_salary, 2)
    total_compensation = round(total_compensation + plus_one_amount, 2)

print(f"""【离职补偿与赔偿计算明细】
1. 劳动者原月均工资: {monthly_salary:,.2f} 元
2. 累计工作年限换算 (N 值): {n_val:.1f} 个月薪资
3. 社平工资封顶核算: {cap_tip}
4. 计算模式与依据: {type_desc}
5. 赔偿金/补偿金基本数额: {compensation:,.2f} 元
6. 代通知金 (+1 部分): {plus_one_amount:,.2f} 元
7. 累计应支付总额: {total_compensation:,.2f} 元""")

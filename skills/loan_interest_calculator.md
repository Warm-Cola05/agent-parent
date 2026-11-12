---
name: loan_interest_calculator
displayName: 房贷与商业贷款计算器
description: 输入贷款本金、年化利率、还款月数及还款方式（等额本息/等额本金），精确测算每月还款额(月供)、总利息及总还款额明细。
scriptType: PYTHON
inputSchema: |
  {
    "type": "object",
    "properties": {
      "principal": {
        "type": "number",
        "description": "贷款本金总额（元），例如 1000000 代表 100 万元"
      },
      "annualRatePercent": {
        "type": "number",
        "description": "贷款年化基准利率百分比（%），例如 3.85 代表 3.85%"
      },
      "termMonths": {
        "type": "integer",
        "description": "贷款期限总月数，例如 360 代表 30 年，240 代表 20 年"
      },
      "repayType": {
        "type": "integer",
        "description": "还款方式类型：1 代表等额本息（每月月供固定），2 代表等额本金（每月月供逐月递减）",
        "enum": [1, 2],
        "default": 1
      }
    },
    "required": ["principal", "annualRatePercent", "termMonths", "repayType"]
  }
---

params = json.loads(arguments) if arguments and arguments.strip() else {}
principal = float(params.get("principal", 0))
annual_rate = float(params.get("annualRatePercent", 0))
term_months = int(params.get("termMonths", 0))
repay_type = int(params.get("repayType", 1))

if principal <= 0 or annual_rate <= 0 or term_months <= 0:
    print("输入的贷款本金、利率和期数必须大于 0。")
    sys.exit(0)

monthly_rate = (annual_rate / 100.0) / 12.0

if repay_type == 1:
    # 等额本息计算公式：每月还款额 = [本金 * 月利率 * (1 + 月利率)^期数] / [(1 + 月利率)^期数 - 1]
    pow_val = (1.0 + monthly_rate) ** term_months
    monthly_repayment = round((principal * monthly_rate * pow_val) / (pow_val - 1.0), 2)
    total_repay = round(monthly_repayment * term_months, 2)
    total_interest = round(total_repay - principal, 2)

    print(f"""【贷款计算结果 (等额本息)】
- 贷款本金: {principal:,.2f} 元
- 贷款期限: {term_months} 个月
- 年利率: {annual_rate:.2f}%
- 每月月供 (固定): {monthly_repayment:,.2f} 元
- 总利息金额: {total_interest:,.2f} 元
- 累计还款本息和: {total_repay:,.2f} 元""")

elif repay_type == 2:
    # 等额本金：每月归还本金 = 本金 / 期数
    monthly_principal = principal / term_months
    first_month_repay = round(monthly_principal + principal * monthly_rate, 2)
    last_month_repay = round(monthly_principal + monthly_principal * monthly_rate, 2)
    
    # 总利息 = [ (首月利息 + 末月利息) * 期数 ] / 2
    first_month_interest = principal * monthly_rate
    last_month_interest = monthly_principal * monthly_rate
    total_interest = round(((first_month_interest + last_month_interest) * term_months) / 2.0, 2)
    total_repay = round(principal + total_interest, 2)
    principal_decrease = round(principal * monthly_rate / term_months, 2)

    print(f"""【贷款计算结果 (等额本金)】
- 贷款本金: {principal:,.2f} 元
- 贷款期限: {term_months} 个月
- 年利率: {annual_rate:.2f}%
- 首月月供: {first_month_repay:,.2f} 元 (逐月递减)
- 末月月供: {last_month_repay:,.2f} 元
- 每月本金递减额: {principal_decrease:,.2f} 元
- 总利息金额: {total_interest:,.2f} 元
- 累计还款本息和: {total_repay:,.2f} 元""")

else:
    print("未知的还款方式类型。1 代表等额本息，2 代表等额本金。")

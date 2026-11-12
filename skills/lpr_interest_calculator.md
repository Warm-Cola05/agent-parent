---
name: lpr_interest_calculator
displayName: 民间借贷合法利息核算器 (4倍LPR)
description: 输入借款本金、合同约定年利率和借款期限，对照最高法民间借贷司法解释（一年期 LPR 的 4 倍保护上限），自动判定约定利息是否超标并计算合法保护利息额。
scriptType: PYTHON
inputSchema: |
  {
    "type": "object",
    "properties": {
      "principal": {
        "type": "number",
        "description": "借款本金金额（元），例如 200000 代表 20 万元"
      },
      "agreedRatePercent": {
        "type": "number",
        "description": "借贷双方在合同中约定的年化利率百分比（%），例如 15 代表 15%"
      },
      "durationMonths": {
        "type": "integer",
        "description": "借款总月数，例如 12 代表 1 年，24 代表 2 年"
      },
      "currentLpr": {
        "type": "number",
        "description": "可选，当前参考的一年期贷款市场报价利率 LPR（%），默认为 3.45%",
        "default": 3.45
      }
    },
    "required": ["principal", "agreedRatePercent", "durationMonths"]
  }
---

params = json.loads(arguments) if arguments and arguments.strip() else {}
principal = float(params.get("principal", 0))
agreed_rate = float(params.get("agreedRatePercent", 0))
duration_months = int(params.get("durationMonths", 0))
current_lpr = float(params.get("currentLpr", 3.45))

if principal <= 0 or agreed_rate <= 0 or duration_months <= 0:
    print("借款本金、约定利率和借款时长必须大于 0。")
    sys.exit(0)

# 最高法保护上限：一年期 LPR 的 4 倍
max_legal_rate = round(current_lpr * 4, 2)

# 1. 计算约定利息 = 本金 * 约定年利率 * (月数 / 12)
agreed_interest = round(principal * (agreed_rate / 100.0) * (duration_months / 12.0), 2)

# 2. 计算法定保护上限利息 = 本金 * 4倍 LPR * (月数 / 12)
max_legal_interest = round(principal * (max_legal_rate / 100.0) * (duration_months / 12.0), 2)

if agreed_rate > max_legal_rate:
    valid_interest = max_legal_interest
    invalid_interest = round(agreed_interest - max_legal_interest, 2)
    result_status = (
        f"【警示】约定的年利率 {agreed_rate:.2f}% 超过了最高人民法院规定的民间借贷合法利率上限"
        f"（一年期 LPR {current_lpr:.2f}% 的 4 倍即 {max_legal_rate:.2f}%）！"
        f"超出部分的利息（{invalid_interest:,.2f} 元）法律不予保护，借款人可以拒绝支付，已支付的超出部分有权要求退还。"
    )
else:
    valid_interest = agreed_interest
    result_status = (
        f"【合规】约定的年利率 {agreed_rate:.2f}% 未超过司法保护上限（{max_legal_rate:.2f}%），"
        "属于合法有效的民事约定，受法律完全保护。"
    )

print(f"""【民间借贷利息核算报告】
1. 借款本金: {principal:,.2f} 元
2. 借款期限: {duration_months} 个月
3. 合法利息上限 (LPR {current_lpr:.2f}% * 4): {max_legal_rate:.2f}%
4. 双方约定年利率: {agreed_rate:.2f}%
5. 累计约定利息额: {agreed_interest:,.2f} 元
6. 法律支持的最高利息额: {max_legal_interest:,.2f} 元
7. 实际受法律保护利息额: {valid_interest:,.2f} 元
8. 合规性分析结论: {result_status}""")

---
name: litigation_fee_calculator
displayName: 民事诉讼案件受理费计算器
description: 根据国务院《诉讼费用交纳办法》标准，依据民事财产案件一审起诉标的额，自动匹配累进费率阶梯并计算应向法院预交的起诉受理费及减半收取金额。
scriptType: PYTHON
inputSchema: |
  {
    "type": "object",
    "properties": {
      "claimAmount": {
        "type": "number",
        "description": "案件争议标的额/诉讼请求请求金额（元），例如 150000 代表 15 万元"
      }
    },
    "required": ["claimAmount"]
  }
---

params = json.loads(arguments) if arguments and arguments.strip() else {}
claim_amount = float(params.get("claimAmount", 0))

if claim_amount <= 0:
    print("诉讼标的额必须大于 0 元。")
    sys.exit(0)

# 《诉讼费用交纳办法》第十三条：财产案件根据诉讼请求的金额或者价额，按照下列比例分段累计交纳：
if claim_amount <= 10000:
    fee = 50.0
    formula_detail = "不超过 10,000 元，按件固定交纳 50 元。"
elif claim_amount <= 100000:
    fee = claim_amount * 0.025 - 200.0
    formula_detail = "10,000 元至 100,000 元部分：标的额 * 2.5% - 200 元。"
elif claim_amount <= 200000:
    fee = claim_amount * 0.02 + 300.0
    formula_detail = "100,000 元至 200,000 元部分：标的额 * 2.0% + 300 元。"
elif claim_amount <= 500000:
    fee = claim_amount * 0.015 + 1300.0
    formula_detail = "200,000 元至 500,000 元部分：标的额 * 1.5% + 1300 元。"
elif claim_amount <= 1000000:
    fee = claim_amount * 0.01 + 3800.0
    formula_detail = "500,000 元至 1,000,000 元部分：标的额 * 1.0% + 3800 元。"
elif claim_amount <= 2000000:
    fee = claim_amount * 0.009 + 4800.0
    formula_detail = "1,000,000 元至 2,000,000 元部分：标的额 * 0.9% + 4800 元。"
elif claim_amount <= 5000000:
    fee = claim_amount * 0.008 + 6800.0
    formula_detail = "2,000,000 元至 5,000,000 元部分：标的额 * 0.8% + 6800 元。"
elif claim_amount <= 10000000:
    fee = claim_amount * 0.007 + 11800.0
    formula_detail = "5,000,000 元至 10,000,000 元部分：标的额 * 0.7% + 11800 元。"
elif claim_amount <= 20000000:
    fee = claim_amount * 0.006 + 21800.0
    formula_detail = "10,000,000 元至 20,000,000 元部分：标的额 * 0.6% + 21800 元。"
else:
    fee = claim_amount * 0.005 + 41800.0
    formula_detail = "超过 20,000,000 元部分：标的额 * 0.5% + 41800 元。"

final_fee = round(fee, 2)
half_fee = round(final_fee * 0.5, 2)

print(f"""【财产案件一审诉讼费计算结果】
1. 案件起诉标的额: {claim_amount:,.2f} 元
2. 适用计算公式: {formula_detail}
3. 应交纳诉讼受理费: {final_fee:,.2f} 元
4. 提示（减半收取适用简易程序/调解结案等）: {half_fee:,.2f} 元""")

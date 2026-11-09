package com.szb.agent.admin.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 贷款/房贷计算器。
 * 支持等额本息和等额本金两种主流还款方式的月供及利息计算。
 */
@Component
public class LoanInterestCalculatorTool implements BaseTool {

    /**
     * 计算商业贷款的还款计划及总利息。
     *
     * @param principal 贷款本金（元），例如 1000000 代表 100 万元
     * @param annualRatePercent 年利率百分比（%），例如 4.2 代表 4.2%
     * @param termMonths 贷款期限（月），例如 360 代表 30 年
     * @param repayType 还款方式：1 代表等额本息，2 代表等额本金
     * @return 格式化后的贷款利息计算计划明细
     */
    @Tool(name = "loan_interest_calculator",
          description = "输入本金、年利率、期数、还款方式，计算出商业贷款的每月还款额(月供)、总利息及总还款额")
    public String calculateLoan(double principal, double annualRatePercent, int termMonths, int repayType) {
        if (principal <= 0 || annualRatePercent <= 0 || termMonths <= 0) {
            return "输入的贷款本金、利率和期数必须大于 0。";
        }

        double monthlyRate = (annualRatePercent / 100) / 12;
        BigDecimal bdPrincipal = BigDecimal.valueOf(principal);

        if (repayType == 1) {
            // 等额本息计算公式：每月还款额 = [本金 * 月利率 * (1 + 月利率)^期数] / [(1 + 月利率)^期数 - 1]
            double pow = Math.pow(1 + monthlyRate, termMonths);
            double monthlyRepayment = (principal * monthlyRate * pow) / (pow - 1);

            BigDecimal bdMonthly = BigDecimal.valueOf(monthlyRepayment).setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalRepay = bdMonthly.multiply(BigDecimal.valueOf(termMonths)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalInterest = totalRepay.subtract(bdPrincipal).setScale(2, RoundingMode.HALF_UP);

            return String.format("【贷款计算结果 (等额本息)】\n" +
                    "- 贷款本金: %,.2f 元\n" +
                    "- 贷款期限: %d 个月\n" +
                    "- 年利率: %.2f%%\n" +
                    "- 每月月供 (固定): %,.2f 元\n" +
                    "- 总利息金额: %,.2f 元\n" +
                    "- 累计还款本息和: %,.2f 元",
                    principal, termMonths, annualRatePercent, bdMonthly.doubleValue(), totalInterest.doubleValue(), totalRepay.doubleValue());
        } else if (repayType == 2) {
            // 等额本金：每月还款 = (本金 / 期数) + (本金 - 已归还本金累计) * 月利率
            BigDecimal monthlyPrincipal = bdPrincipal.divide(BigDecimal.valueOf(termMonths), 10, RoundingMode.HALF_UP);
            BigDecimal firstMonthRepay = monthlyPrincipal.add(bdPrincipal.multiply(BigDecimal.valueOf(monthlyRate))).setScale(2, RoundingMode.HALF_UP);
            BigDecimal lastMonthRepay = monthlyPrincipal.add(monthlyPrincipal.multiply(BigDecimal.valueOf(monthlyRate))).setScale(2, RoundingMode.HALF_UP);

            // 等额本金总利息 = [ (等额本金首月利息 + 等额本金末月利息) * 期数 ] / 2
            BigDecimal firstMonthInterest = bdPrincipal.multiply(BigDecimal.valueOf(monthlyRate));
            BigDecimal lastMonthInterest = monthlyPrincipal.multiply(BigDecimal.valueOf(monthlyRate));
            BigDecimal totalInterest = firstMonthInterest.add(lastMonthInterest)
                    .multiply(BigDecimal.valueOf(termMonths))
                    .divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            BigDecimal totalRepay = bdPrincipal.add(totalInterest).setScale(2, RoundingMode.HALF_UP);

            return String.format("【贷款计算结果 (等额本金)】\n" +
                    "- 贷款本金: %,.2f 元\n" +
                    "- 贷款期限: %d 个月\n" +
                    "- 年利率: %.2f%%\n" +
                    "- 首月月供: %,.2f 元 (逐月递减)\n" +
                    "- 末月月供: %,.2f 元\n" +
                    "- 每月本金递减额: %,.2f 元\n" +
                    "- 总利息金额: %,.2f 元\n" +
                    "- 累计还款本息和: %,.2f 元",
                    principal, termMonths, annualRatePercent, firstMonthRepay.doubleValue(), lastMonthRepay.doubleValue(), 
                    bdPrincipal.multiply(BigDecimal.valueOf(monthlyRate)).divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_UP).doubleValue(),
                    totalInterest.doubleValue(), totalRepay.doubleValue());
        } else {
            return "未知的还款方式类型。1 代表等额本息，2 代表等额本金。";
        }
    }
}

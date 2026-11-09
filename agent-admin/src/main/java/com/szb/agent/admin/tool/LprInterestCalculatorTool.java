package com.szb.agent.admin.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 民间借贷合法利息（LPR 4倍）计算工具。
 * 依据最高人民法院《关于审理民间借贷案件适用法律若干问题的规定》，保护上限为一年期贷款市场报价利率（LPR）的4倍。
 */
@Component
public class LprInterestCalculatorTool implements BaseTool {

    // 默认参考当前一年期 LPR 利率为 3.45%，其 4 倍为 13.80%
    private static final double DEFAULT_LPR = 3.45;

    /**
     * 根据本金、约定年利率和借款时长，计算合法受法律保护的利息上限与溢出提示。
     *
     * @param principal 借款本金金额（元），例如 200000 代表 20 万元
     * @param agreedRatePercent 借贷双方约定的年利率百分比（%），例如 15 代表 15%
     * @param durationMonths 借款总月数，例如 12 代表 1 年
     * @return 格式化后的利息对比与合法上限判定报告
     */
    @Tool(name = "lpr_interest_calculator",
          description = "输入本金、合同约定年利率和借款期限，自动对比当前 4 倍 LPR 合法保护利息上限，判断利息是否超标并计算利息额")
    public String calculateLegalInterest(double principal, double agreedRatePercent, int durationMonths) {
        if (principal <= 0 || agreedRatePercent <= 0 || durationMonths <= 0) {
            return "借款本金、约定利率和借款时长必须大于 0。";
        }

        BigDecimal bdPrincipal = BigDecimal.valueOf(principal);
        double maxLegalRate = DEFAULT_LPR * 4; // 四倍 LPR 保护上限，如 13.8%

        // 1. 计算约定利息
        // 合同约定利息 = 本金 * 约定年利率 * (月数 / 12)
        BigDecimal agreedInterest = bdPrincipal
                .multiply(BigDecimal.valueOf(agreedRatePercent / 100))
                .multiply(BigDecimal.valueOf(durationMonths))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        // 2. 计算法定保护上限利息
        // 受法律保护的最大利息 = 本金 * 4倍 LPR * (月数 / 12)
        BigDecimal maxLegalInterest = bdPrincipal
                .multiply(BigDecimal.valueOf(maxLegalRate / 100))
                .multiply(BigDecimal.valueOf(durationMonths))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        String resultStatus;
        BigDecimal validInterest;
        BigDecimal invalidInterest = BigDecimal.ZERO;

        if (agreedRatePercent > maxLegalRate) {
            validInterest = maxLegalInterest;
            invalidInterest = agreedInterest.subtract(maxLegalInterest).setScale(2, RoundingMode.HALF_UP);
            resultStatus = String.format("【警示】约定的年利率 %.2f%% 超过了最高人民法院规定的民间借贷合法利率上限（一年期 LPR 的 4 倍即 %.2f%%）！" +
                            "超出部分的利息（%,.2f 元）法律不予保护，借款人可以拒绝支付，已支付的超出部分有权要求退还。", 
                    agreedRatePercent, maxLegalRate, invalidInterest.doubleValue());
        } else {
            validInterest = agreedInterest;
            resultStatus = String.format("【合规】约定的年利率 %.2f%% 未超过司法保护上限（%.2f%%），属于合法有效的民事约定，受法律完全保护。", 
                    agreedRatePercent, maxLegalRate);
        }

        return String.format("【民间借贷利息核算报告】\n" +
                "1. 借款本金: %,.2f 元\n" +
                "2. 借款期限: %d 个月\n" +
                "3. 合法利息上限 (LPR %.2f%% * 4): %.2f%%\n" +
                "4. 双方约定年利率: %.2f%%\n" +
                "5. 累计约定利息额: %,.2f 元\n" +
                "6. 法律支持的最高利息额: %,.2f 元\n" +
                "7. 实际受法律保护利息额: %,.2f 元\n" +
                "8. 合规性分析结论: %s",
                principal, durationMonths, DEFAULT_LPR, maxLegalRate, agreedRatePercent, 
                agreedInterest.doubleValue(), maxLegalInterest.doubleValue(), validInterest.doubleValue(), resultStatus);
    }
}

package com.szb.agent.admin.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 诉讼费用计算工具
 * 根据《诉讼费用交纳办法》标准，自动根据纠纷案件标的额计算一审民事财产案件的受理费金额。
 */
@Component
public class LitigationFeeCalculatorTool implements BaseTool {

    /**
     * 计算民事财产案件一审诉讼受理费。
     *
     * @param claimAmount 案件标的额（单位：元），例如 150000 代表 15 万元
     * @return 格式化的受理费计算结果与明细报告
     */
    @Tool(name = "litigation_fee_calculator", 
          description = "根据诉讼标的额计算一审民事财产案件需要向法院交纳的起诉受理费金额（元）")
    public String calculatePropertyCaseFee(double claimAmount) {
        if (claimAmount <= 0) {
            return "诉讼标的额必须大于 0 元。";
        }

        BigDecimal amount = BigDecimal.valueOf(claimAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee;
        String formulaDetail;

        if (amount.compareTo(BigDecimal.valueOf(10000)) <= 0) {
            fee = BigDecimal.valueOf(50);
            formulaDetail = "不超过 10,000 元，按件固定交纳 50 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(100000)) <= 0) {
            // 1万 ~ 10万：2.5% - 200元
            fee = amount.multiply(BigDecimal.valueOf(0.025)).subtract(BigDecimal.valueOf(200));
            formulaDetail = "10,000 元至 100,000 元部分：标的额 * 2.5% - 200 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(200000)) <= 0) {
            // 10万 ~ 20万：2% + 300元
            fee = amount.multiply(BigDecimal.valueOf(0.02)).add(BigDecimal.valueOf(300));
            formulaDetail = "100,000 元至 200,000 元部分：标的额 * 2.0% + 300 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(500000)) <= 0) {
            // 20万 ~ 50万：1.5% + 1300元
            fee = amount.multiply(BigDecimal.valueOf(0.015)).add(BigDecimal.valueOf(1300));
            formulaDetail = "200,000 元至 500,000 元部分：标的额 * 1.5% + 1300 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(1000000)) <= 0) {
            // 50万 ~ 100万：1% + 3800元
            fee = amount.multiply(BigDecimal.valueOf(0.01)).add(BigDecimal.valueOf(3800));
            formulaDetail = "500,000 元至 1,000,000 元部分：标的额 * 1.0% + 3800 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(2000000)) <= 0) {
            // 100万 ~ 200万：0.9% + 4800元
            fee = amount.multiply(BigDecimal.valueOf(0.009)).add(BigDecimal.valueOf(4800));
            formulaDetail = "1,000,000 元至 2,000,000 元部分：标的额 * 0.9% + 4800 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(5000000)) <= 0) {
            // 200万 ~ 500万：0.8% + 6800元
            fee = amount.multiply(BigDecimal.valueOf(0.008)).add(BigDecimal.valueOf(6800));
            formulaDetail = "2,000,000 元至 5,000,000 元部分：标的额 * 0.8% + 6800 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(10000000)) <= 0) {
            // 500万 ~ 1000万：0.7% + 11800元
            fee = amount.multiply(BigDecimal.valueOf(0.007)).add(BigDecimal.valueOf(11800));
            formulaDetail = "5,000,000 元至 10,000,000 元部分：标的额 * 0.7% + 11800 元。";
        } else if (amount.compareTo(BigDecimal.valueOf(20000000)) <= 0) {
            // 1000万 ~ 2000万：0.6% + 21800元
            fee = amount.multiply(BigDecimal.valueOf(0.006)).add(BigDecimal.valueOf(21800));
            formulaDetail = "10,000,000 元至 20,000,000 元部分：标的额 * 0.6% + 21800 元。";
        } else {
            // 2000万以上：0.5% + 41800元
            fee = amount.multiply(BigDecimal.valueOf(0.005)).add(BigDecimal.valueOf(41800));
            formulaDetail = "超过 20,000,000 元部分：标的额 * 0.5% + 41800 元。";
        }

        // 四舍五入保留两位小数
        BigDecimal finalFee = fee.setScale(2, RoundingMode.HALF_UP);
        // 减半收取通常适用于简易程序审理等，可作为提示
        BigDecimal halfFee = finalFee.multiply(BigDecimal.valueOf(0.5)).setScale(2, RoundingMode.HALF_UP);

        return String.format("【财产案件一审诉讼费计算结果】\n" +
                "1. 案件起诉标的额: %,.2f 元\n" +
                "2. 适用计算公式: %s\n" +
                "3. 应交纳诉讼受理费: %,.2f 元\n" +
                "4. 提示（减半收取适用简易程序/调解结案等）: %,.2f 元", 
                amount.doubleValue(), formulaDetail, finalFee.doubleValue(), halfFee.doubleValue());
    }
}

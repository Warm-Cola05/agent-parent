package com.szb.agent.admin.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 个人所得税（个税）估算器。
 * 依据中国最新个税计算规则（起征点 5000 元/月），计算每月个税及税后实发工资。
 */
@Component
public class TaxCalculatorTool implements BaseTool {

    /**
     * 计算并输出个人所得税及税后到手薪资。
     *
     * @param grossSalary 税前月工薪收入（元），例如 15000
     * @param socialDeduction 个人承担的社会保险和公积金扣除额（元），例如 1800
     * @param specialDeduction 个人申报的专项附加扣除金额（如房租、子女教育、赡养老人等总和，元），例如 1500
     * @return 格式化后的个税扣除与实发工资明细
     */
    @Tool(name = "tax_calculator",
          description = "输入税前月薪、社保公积金个人扣除额、专项附加扣除额，计算月应纳税额、个税金额及税后实发到手工资")
    public String calculateTax(double grossSalary, double socialDeduction, double specialDeduction) {
        if (grossSalary <= 0) {
            return "税前工资必须大于 0 元。";
        }

        BigDecimal bdGross = BigDecimal.valueOf(grossSalary);
        BigDecimal bdThreshold = BigDecimal.valueOf(5000); // 起征点
        BigDecimal bdSocial = BigDecimal.valueOf(Math.max(0, socialDeduction));
        BigDecimal bdSpecial = BigDecimal.valueOf(Math.max(0, specialDeduction));

        // 应纳税所得额 = 税前工资 - 5000 - 社保个人扣除 - 专项附加扣除
        BigDecimal taxableIncome = bdGross.subtract(bdThreshold).subtract(bdSocial).subtract(bdSpecial);

        if (taxableIncome.compareTo(BigDecimal.ZERO) <= 0) {
            return String.format("【个税计算结果明细】\n" +
                    "- 税前月薪: %,.2f 元\n" +
                    "- 专项扣除项 (社保等): %,.2f 元\n" +
                    "- 专项附加扣除额: %,.2f 元\n" +
                    "- 应纳税所得额: 0.00 元 (未达到纳税标准)\n" +
                    "- 本月应纳个税: 0.00 元\n" +
                    "- 实发到手工资: %,.2f 元",
                    grossSalary, bdSocial.doubleValue(), bdSpecial.doubleValue(), bdGross.subtract(bdSocial).doubleValue());
        }

        double rate;
        double quickDeduction;

        // 根据月度级联税率阶梯匹配（简化按月换算）
        double incomeVal = taxableIncome.doubleValue();
        if (incomeVal <= 3000) {
            rate = 0.03;
            quickDeduction = 0;
        } else if (incomeVal <= 12000) {
            rate = 0.10;
            quickDeduction = 210;
        } else if (incomeVal <= 25000) {
            rate = 0.20;
            quickDeduction = 1410;
        } else if (incomeVal <= 35000) {
            rate = 0.25;
            quickDeduction = 2660;
        } else if (incomeVal <= 55000) {
            rate = 0.30;
            quickDeduction = 4410;
        } else if (incomeVal <= 80000) {
            rate = 0.35;
            quickDeduction = 7160;
        } else {
            rate = 0.45;
            quickDeduction = 15160;
        }

        // 个税 = 应纳税所得额 * 税率 - 速算扣除数
        BigDecimal tax = taxableIncome.multiply(BigDecimal.valueOf(rate))
                .subtract(BigDecimal.valueOf(quickDeduction))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal netSalary = bdGross.subtract(bdSocial).subtract(tax).setScale(2, RoundingMode.HALF_UP);

        return String.format("【个税计算结果明细】\n" +
                "- 税前月薪: %,.2f 元\n" +
                "- 专项扣除项 (社保等): %,.2f 元\n" +
                "- 专项附加扣除额: %,.2f 元\n" +
                "- 应纳税所得额: %,.2f 元\n" +
                "- 适用税率: %d%% (速算扣除数: %,.2f 元)\n" +
                "- 本月应交个税: %,.2f 元\n" +
                "- 税后实发到手工资: %,.2f 元",
                grossSalary, bdSocial.doubleValue(), bdSpecial.doubleValue(), taxableIncome.doubleValue(),
                (int)(rate * 100), quickDeduction, tax.doubleValue(), netSalary.doubleValue());
    }
}

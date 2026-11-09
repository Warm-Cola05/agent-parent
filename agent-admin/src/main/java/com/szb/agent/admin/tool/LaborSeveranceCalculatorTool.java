package com.szb.agent.admin.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 离职补偿金与赔偿金（N/N+1/2N）计算工具。
 * 依据《中华人民共和国劳动合同法》第47条、第40条、第87条规定。
 *
 * 【具体业务逻辑规则如下】：
 * 1. 工作年限折算（N 值计算）：
 *    - 每满 1 年，支付 1 个月工资补偿。
 *    - 6 个月以上不满 1 年，按 1 年计算（即 +1.0 N）。
 *    - 不满 6 个月，按半个月计算（即 +0.5 N）。
 * 2. 封顶限制审核（社平工资 3 倍封顶）：
 *    - 若劳动者月平均工资高于当地社平月均工资的 3 倍，计发基数强制按 3 倍社平封顶。
 *    - 在此封顶情况下，向其支付经济补偿的年限最高不超过 12 年（N 值上限为 12.0）。
 * 3. 解除模式区分（N 与 2N）：
 *    - 合法解除/裁员：支付经济补偿金（标的 = 基数 * N）。
 *    - 违法解除（isEmployerUnlawful = true）：依据第87条，支付双倍赔偿金（标的 = 基数 * N * 2）。
 * 4. 代通知金（+1 代通知费）：
 *    - 依据第40条特定情形，若用人单位未提前 30 天书面通知解除，需额外支付 1 个月未封顶的劳动者上月工资。
 */
@Component
public class LaborSeveranceCalculatorTool implements BaseTool {

    /**
     * 计算劳动者在离职、被裁员、被违法解除劳动合同时的经济补偿金或赔偿金明细。
     *
     * @param monthlySalary 劳动者离职前12个月的平均月工资（元）
     * @param serviceMonths 在当前公司的累计工作月数（如工作1年3个月，则填写 15）
     * @param cityAverageSalary 可选，当地社平月平均工资（元）。若不为空且工资超社平3倍，将触发三倍封顶计算（封顶上限12年限制）
     * @param isEmployerUnlawful 是否为违法解除。如果为 true，计算 2N 赔偿金；如果为 false，计算 N 经济补偿金
     * @param hasNPlusOne 是否包含代通知金（即“+1”部分）。若为 true，额外加 1 个月工资作为代通知金
     * @return 格式化后的离职补偿计算明细报告
     */
    @Tool(name = "labor_severance_calculator",
          description = "输入月薪、工作时长(月)、当地社平工资、是否违法解除、是否加代通知金，计算劳动仲裁中的经济补偿金(N)、赔偿金(2N)或N+1明细")
    public String calculateSeverance(double monthlySalary, int serviceMonths, Double cityAverageSalary, 
                                     boolean isEmployerUnlawful, boolean hasNPlusOne) {
        if (monthlySalary <= 0 || serviceMonths <= 0) {
            return "输入的月均工资和工作月数必须大于 0。";
        }

        // 1. 计算折算年限（N值）
        // 劳动合同法第47条：每满一年支付一个月；六个月以上不满一年按一年计；不满六个月按半个月计。
        double nVal = serviceMonths / 12;
        int remainingMonths = serviceMonths % 12;
        if (remainingMonths >= 6) {
            nVal += 1.0;
        } else if (remainingMonths > 0) {
            nVal += 0.5;
        }

        BigDecimal baseSalary = BigDecimal.valueOf(monthlySalary);
        String capTip = "未触发封顶上限限制。";

        // 2. 检查是否触发三倍社平封顶限制
        if (cityAverageSalary != null && cityAverageSalary > 0) {
            BigDecimal threeTimesAverage = BigDecimal.valueOf(cityAverageSalary).multiply(BigDecimal.valueOf(3));
            if (baseSalary.compareTo(threeTimesAverage) > 0) {
                baseSalary = threeTimesAverage;
                capTip = String.format("已触发封顶！劳动者月均工资超过当地社平三倍，按封顶上限 %,.2f 元计算。", threeTimesAverage.doubleValue());
                // 封顶时，支付年限最高不超过12年
                if (nVal > 12.0) {
                    nVal = 12.0;
                    capTip += " 并且补偿年限按最高 12 年上限封顶计算。";
                }
            }
        }

        // 3. 计算 N 的基本补偿金额
        BigDecimal nAmount = baseSalary.multiply(BigDecimal.valueOf(nVal)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCompensation;
        String typeDesc;

        // 4. 根据是否违法解除区分赔偿金 (2N) 或补偿金 (N)
        if (isEmployerUnlawful) {
            totalCompensation = nAmount.multiply(BigDecimal.valueOf(2)).setScale(2, RoundingMode.HALF_UP);
            typeDesc = String.format("用人单位违法解除，按双倍赔偿金 (2N) 标准计算，公式：N 的补偿 (%,.2f) * 2", nAmount.doubleValue());
        } else {
            totalCompensation = nAmount;
            typeDesc = "正常解除/裁员，按经济补偿金 (N) 标准计算。";
        }

        // 5. 检查是否包含代通知金 (N+1)
        BigDecimal plusOneAmount = BigDecimal.ZERO;
        if (hasNPlusOne) {
            // 代通知金为劳动者上一个月工资，这里统一用输入的基本月薪算
            plusOneAmount = BigDecimal.valueOf(monthlySalary).setScale(2, RoundingMode.HALF_UP);
            totalCompensation = totalCompensation.add(plusOneAmount);
        }

        return String.format("【离职补偿与赔偿计算明细】\n" +
                "1. 劳动者原月均工资: %,.2f 元\n" +
                "2. 累计工作年限换算 (N 值): %.1f 个月薪资\n" +
                "3. 社平工资封顶核算: %s\n" +
                "4. 计算模式与依据: %s\n" +
                "5. 赔偿金/补偿金基本数额: %,.2f 元\n" +
                "6. 代通知金 (+1 部分): %,.2f 元\n" +
                "7. 累计应支付总额: %,.2f 元",
                monthlySalary, nVal, capTip, typeDesc, 
                (isEmployerUnlawful ? nAmount.multiply(BigDecimal.valueOf(2)).doubleValue() : nAmount.doubleValue()), 
                plusOneAmount.doubleValue(), totalCompensation.doubleValue());
    }
}

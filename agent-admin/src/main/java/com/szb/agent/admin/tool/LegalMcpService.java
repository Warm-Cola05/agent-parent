package com.szb.agent.admin.tool;

import org.springaicommunity.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

/**
 * MCP Server 暴露的法律工具与资源服务
 */
@Component
public class LegalMcpService {

    @McpTool(description = "根据模板名称查询标准的法律文书模板，支持: '劳动合同', '房屋租赁合同', '借款协议'")
    public String queryLegalTemplate(String templateName) {
        if (templateName == null) {
            return "模板名称不能为空";
        }
        if (templateName.contains("劳动")) {
            return "【标准劳动合同模板】\n" +
                    "甲方（雇主）：___________________\n" +
                    "乙方（雇员）：___________________\n" +
                    "第一条 合同期限：本合同为固定期限劳动合同，自____年__月__日起至____年__月__日止。\n" +
                    "第二条 工作内容：乙方同意担任_________岗位。\n" +
                    "第三条 劳动报酬：甲方每月以货币形式向乙方支付基本工资人民币______元。\n" +
                    "第四条 违约责任与解除条款依照《中华人民共和国劳动合同法》执行。";
        } else if (templateName.contains("租赁") || templateName.contains("租房")) {
            return "【标准房屋租赁合同模板】\n" +
                    "出租方（甲方）：___________________\n" +
                    "承租方（乙方）：___________________\n" +
                    "第一条 租赁房屋位于：___________________\n" +
                    "第二条 租期自____年__月__日起至____年__月__日止，租金为每月人民币______元。\n" +
                    "第三条 押金为_____个月租金。任何一方违约需支付违约金人民币______元。";
        } else if (templateName.contains("借") || templateName.contains("欠条")) {
            return "【标准借款协议模板】\n" +
                    "出借人（甲方）：___________________\n" +
                    "借款人（乙方）：___________________\n" +
                    "第一条 借款金额：人民币______元整。\n" +
                    "第二条 借款利息：年利率约定为______%（不得超出中国人民银行授权全国银行间同业拆借中心公布的同期LPR的4倍）。\n" +
                    "第三条 借款期限：自____年__月__日起至____年__月__日止。";
        }
        return "未找到对应名称的文书模板，请尝试输入'劳动合同'、'房屋租赁合同'或'借款协议'。";
    }

    @McpTool(description = "查询法律专业学术名词定义，支持: 'LPR', 'N加1', '经济补偿金'")
    public String getLegalDefinition(String term) {
        if (term == null) {
            return "查询词不能为空";
        }
        if (term.toUpperCase().contains("LPR")) {
            return "【LPR（贷款市场报价利率）】\n" +
                    "由中国人民银行授权全国银行间同业拆借中心计算并公布的基础性贷款参考利率。\n" +
                    "根据最高人民法院司法解释，民间借贷年利率上限不得超过合同成立时一年期LPR的4倍。";
        } else if (term.contains("N加1") || term.contains("N+1")) {
            return "【N+1 补偿金】\n" +
                    "指雇主在无过错解除劳动合同时，未能提前30天书面通知劳动者，除了依法支付经济补偿金（N）外，还需额外支付一个月工资（1）作为代通知金。";
        } else if (term.contains("补偿金")) {
            return "【经济补偿金】\n" +
                    "劳动合同解除或终止时，用人单位依法一次性支付给劳动者的经济补偿。\n" +
                    "计算标准为按劳动者在本单位工作的年限，每满一年支付一个月工资的经济补偿（上限为当地职工月平均工资的3倍，最长不超过12年）。";
        }
        return "暂无收录 '" + term + "' 的定义，请尝试查询'LPR'、'N+1'或'经济补偿金'。";
    }
}

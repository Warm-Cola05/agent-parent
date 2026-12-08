# Spring AI ToolCallback 接口与自定义工具声明

在上节课，我们学习了 Function Calling 的基本概念和 Spring AI 支持的三种主要工具定义写法。本节课我们将深入学习 Spring AI 底层的核心接口 **`ToolCallback` 的设计原理**、解密标记接口 `BaseTool` 与 Spring IOC 容器的**自动化扫描装配回路**，并结合本平台生产环境下的**“中国个人所得税估算器 (`TaxCalculatorTool`)”**开展自定义工具开发实战。

---

## 1. 深入剖析 `ToolCallback` 接口设计

在 Spring AI 框架中，无论我们使用哪种方式（注解、Java Function 还是外部协议）定义工具，它们在底层都会被封装成 `ToolCallback` 接口实例。该接口定义了工具对外的元数据协议和运行时的反射执行路径：

```java
package org.springframework.ai.tool;

public interface ToolCallback {

    /**
     * 获取工具的元数据定义，大模型根据此定义判断何时调用工具，以及参数如何约束
     */
    ToolDefinition getToolDefinition();

    /**
     * 执行工具的具体调用。
     * 大模型返回决策后，Spring AI 拦截其返回的 JSON 参数，传入此方法反射执行，并获取返回的 String 文本
     *
     * @param jsonInput 大模型组装并返回的结构化参数 JSON 字符串
     * @return 工具物理执行完毕后，返回给大模型的文本报告
     */
    String call(String jsonInput);
}
```

### 1.1 `ToolDefinition` 的重要属性
`ToolDefinition` 定义了工具面向 LLM 的“外部契约”，大模型正是根据该契约生成函数调用命令：
* **`name`**：工具的唯一标识名称。命名必须符合正则 `^[a-zA-Z0-9_-]{1,64}$`，否则大模型 SDK 可能会报错拒绝。
* **`description`**：工具的功能描述。**这是提示词工程（Prompt Engineering）极重要的一部分**，必须描述清晰（如“计算个人所得税”），大模型正是在推理过程中匹配此描述，智能决策是否命中本工具。
* **`inputSchema`**：一个 JSON Schema 字符串。它规定了参数名、入参类型、是否必填等。例如：
  ```json
  {
    "type": "object",
    "properties": {
      "grossSalary": {
        "type": "number",
        "description": "税前月工薪收入（元），例如 15000"
      }
    },
    "required": ["grossSalary"]
  }
  ```

#### 1.2 深入理解 JSON Schema 及其在大模型工具调用中的作用
> [!NOTE]
> **什么是 JSON Schema？**
> JSON Schema 是一种用于描述、验证和注释 JSON 数据结构的声明式元数据格式标准。简单来说，它就像是 JSON 数据的“数据库表结构定义（DDL）”或“契约书”。

在 Function Calling 中，JSON Schema 扮演着**“跨语言沟通桥梁”**的关键角色：
1. **大模型的物理盲区**：大语言模型（如 DeepSeek 或 GPT）底层是基于 Python 运行的神经网络模型，它根本无法读取或理解我们 Java 方法的 Class、方法名、以及参数反射。
2. **格式化转换与下发**：当我们在 Java 中声明了工具入参后，Spring AI 底层会自动调用 Jackson 的 Schema 生成模块，将 Java 类及方法入参编译转化为标准的 JSON Schema。
3. **元数据约束与大模型生成**：大模型在接收到这个 JSON Schema 后，便获知了：“该工具需要传入一个名为 `grossSalary` 的浮点数参数，且该参数是必填项”。大模型在做出决策并回传参数时，必须严格遵守这个 Schema 约定的类型进行输出，从而实现了大模型到本地 Java 调用的强类型类型安全约束。

---

## 2. 标记接口 `BaseTool` 与自动化装配原理

如果在开发中每次编写一个新的工具类，都要手动写配置类注册为 Spring Bean 并传给 `MethodToolCallbackProvider` 的工具数组中，会产生大量的重复配饰代码与业务侵入。

为此，本平台设计了**标记接口扫描机制**：

### 2.1 声明标记接口 [BaseTool.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/tool/BaseTool.java)
```java
package com.szb.agent.admin.tool;

/**
 * AI 工具的标记接口。
 * 任何实现该接口的 Spring Bean 都将被系统自动扫描并装配为大模型工具，无需手动配置 bean。
 */
public interface BaseTool {
}
```

### 2.2 Spring Boot 自动化搜集与转换
在 [AiAutoConfiguration.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/config/AiAutoConfiguration.java) 中，我们利用 Spring Framework 的**依赖注入聚合能力**，在方法参数中直接传入 `List<BaseTool> tools`。
Spring 容器会自动把所有实现了 `BaseTool` 接口且标注有 `@Component` / `@Service` 的 Bean 搜集打包传入，并一键组装为 `MethodToolCallbackProvider`：

```java
@Bean
public MethodToolCallbackProvider methodToolCallbackProvider(List<BaseTool> tools) {
    // 将所有 BaseTool 转化为标准 Spring AI 的 ToolCallback 列表并注册到 Spring 上下文中
    return MethodToolCallbackProvider.builder()
            .toolObjects(tools.toArray())
            .build();
}
```

---

## 3. 自定义工具开发实战：个人所得税计算器 (`TaxCalculatorTool`)

下面我们以个税计算器 [TaxCalculatorTool.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/tool/TaxCalculatorTool.java) 为例，编写一个真正的具备多参数推导能力的复杂逻辑工具：

```java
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
     * Java Javadoc 中对入参的注释，会被 Spring AI 框架自动提取作为 JSON Schema 中该参数的 description 字段！
     * 
     * @param grossSalary 税前月工薪收入（元），例如 15000
     * @param socialDeduction 个人承担的社会保险和公积金扣除额（元），例如 1800
     * @param specialDeduction 个人申报的专项附加扣除金额（元），例如 1500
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
```

---

## 4. 运行时大模型交互追踪解析

一旦平台挂载了上述 `TaxCalculatorTool` 工具：
1. **用户输入**：“我税前月薪 20000，社保扣除 2000，专项附加扣除 1000，帮我算下要交多少税，到手能拿多少？”
2. **大模型决策 (Tool Call)**：
   大模型阅读问题，自动匹配并解析出本月个税计算器参数：
   ```json
   {
     "name": "tax_calculator",
     "arguments": {
       "grossSalary": 20000.0,
       "socialDeduction": 2000.0,
       "specialDeduction": 1000.0
     }
   }
   ```
3. **框架拦截执行 (Tool Execution)**：
   Spring AI 拦截上述 JSON 命令，根据 `tax_calculator` 找到 `TaxCalculatorTool` 的 `calculateTax` 方法，通过反射传入参数计算。
4. **得到执行结果并上报 (Tool Result)**：
   得到格式化后的返回文本，二次回复给模型。
5. **模型整理输出 (Final Answer)**：
   模型根据明细数据进行友好问答包装，流式呈献给前端。

---

## 5. 总结

本节课我们落地实现了智能体平台自定义工具开发方案：
* **ToolCallback** 是承载工具元数据 JSON Schema 描述与反射执行 call 逻辑的底座。
* **BaseTool 标记接口** 简化了 Spring Boot 自动扫描注册 MethodToolCallbackProvider 的开发链路，物理杜绝了样板配置。
* **TaxCalculatorTool 实践** 展示了在计算与实时查询场景中，通过标准 Java 编码，动态武装大模型能力的核心思路。

package com.szb.agent.admin;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.deepseek.DeepSeekChatOptions;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import reactor.core.publisher.Flux;

import java.util.concurrent.CountDownLatch;

/**
 * 反应式流式对话 极简测试示例 (Day 10 演示用)
 */
public class ChatModelStreamTest {

    @Test
    public void testStreamChat() throws InterruptedException {
        // 1. 直接通过 Builder 构建 DeepSeekChatModel 客户端 (无需依赖 Spring Context 容器启动)
        String apiKey = "YOUR_DEEPSEEK_API_KEY"; // 填入你的 DeepSeek API Key 即可直接运行
        DeepSeekApi deepSeekApi = DeepSeekApi.builder().apiKey(apiKey).build();
        DeepSeekChatOptions chatOptions = DeepSeekChatOptions.builder()
                .model("deepseek-chat")
                .temperature(0.7)
                .build();

        ChatModel chatModel = DeepSeekChatModel.builder()
                .deepSeekApi(deepSeekApi)
                .defaultOptions(chatOptions)
                .build();

        // 2. 构建 Prompt 对象
        Prompt prompt = new Prompt("请用50字简单介绍什么是 Reactive WebFlux");

        // 3. 调用流式 API，获得响应式流 Flux<ChatResponse>
        Flux<ChatResponse> streamResponse = chatModel.stream(prompt);

        // 异步流计数器，防止 Junit 主线程提前退出
        CountDownLatch latch = new CountDownLatch(1);
        StringBuffer contentBuffer = new StringBuffer();

        // 4. 订阅响应式流，演示流式生命周期算子
        streamResponse
                .map(chunk -> chunk.getResult().getOutput().getText()) // 提取每个增量 Token 片段
                .doOnNext(token -> {
                    contentBuffer.append(token);
                    System.out.print(token); // 模拟前端控制台“打字机”实时逐字输出
                })
                .doOnComplete(() -> {
                    System.out.println("\n=== 流式响应正常完成 ===");
                    System.out.println("最终拼接完整文本大小: " + contentBuffer.length() + " 字");
                    latch.countDown();
                })
                .doOnError(throwable -> {
                    System.err.println("流式响应发生异常: " + throwable.getMessage());
                    latch.countDown();
                })
                .doOnCancel(() -> {
                    System.out.println("客户端取消订阅");
                    latch.countDown();
                })
                .subscribe();

        // 阻塞主线程，等待异步流推送完毕
        latch.await();
    }
}

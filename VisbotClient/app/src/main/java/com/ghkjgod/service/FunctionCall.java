package com.ghkjgod.service;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Function Call 注解
 * 用于标记可以被远程调用的工具函数
 * 
 * 使用示例：
 * @FunctionCall(description = "获取指定城市的天气信息")
 * public String getWeather(String city) { ... }
 * 
 * 会自动生成：
 * - name: "get_weather" (从方法名 getWeather 转换)
 * - parameters: 自动从方法参数解析
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface FunctionCall {
    /**
     * 函数描述（必填）
     */
    String description();
    
    /**
     * 参数描述数组（可选）
     * 用于为每个参数添加描述信息
     * 顺序与方法参数顺序一致
     * 
     * 例如：paramDescriptions = {"城市名称", "日期"}
     */
    String[] paramDescriptions() default {};
    
    /**
     * 必需参数列表（可选）
     * 如果不指定，默认所有参数都是必需的
     * 
     * 例如：requiredParams = {"city"}
     */
    String[] requiredParams() default {};
    
    /**
     * 是否将所有参数类型都声明为 string（可选）
     * 默认 true，兼容 LLM 可能返回字符串的情况
     * 设为 false 则保留原始类型（integer、boolean 等）
     */
    boolean allParamsAsString() default true;

    /**
     * 是否需要通知 LLM 处理工具调用结果（可选）
     * 默认 true，工具执行完成后会将结果发送给 LLM 处理后播放
     * 设为 false 则不发送结果给 LLM，适用于纯动作类工具
     */
    boolean notifyLLM() default true;

    /**
     * 工具执行完成后直接播放的 TTS 消息（可选）
     * 如果设置了此参数且 notifyLLM 为 false，工具执行完成后会直接播放此消息
     * 优先级模式默认为 2（中优先级）
     */
    String ttsMessage() default "";
}

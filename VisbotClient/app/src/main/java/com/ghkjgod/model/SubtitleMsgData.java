package com.ghkjgod.model;

/**
 * 字幕消息数据模型
 */
public class SubtitleMsgData {
    public boolean definite;      // 字幕是否为完整的分句
    public String language;        // 字幕语言
    public boolean paragraph;      // 字幕是否为完整的一句话
    public int sequence;           // 字幕序号
    public String text;            // 字幕文本
    public String userId;          // 字幕来源者 ID
    public int roundId;            // 对话轮次
    public String voiceprintName;  // 声纹名称
    public String voiceprintId;    // 声纹 ID

    @Override
    public String toString() {
        return "SubtitleMsgData{" +
                "definite=" + definite +
                ", language='" + language + '\'' +
                ", paragraph=" + paragraph +
                ", sequence=" + sequence +
                ", text='" + text + '\'' +
                ", userId='" + userId + '\'' +
                ", roundId=" + roundId +
                ", voiceprintName='" + voiceprintName + '\'' +
                ", voiceprintId='" + voiceprintId + '\'' +
                '}';
    }
}


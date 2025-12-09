package com.ghkjgod.ha.model;

import com.google.gson.annotations.SerializedName;
import java.util.Map;

/**
 * Home Assistant 实体数据模型
 * 代表一个智能家居设备或传感器
 */
public class HaEntity {
    @SerializedName("entity_id")
    private String entityId;
    
    @SerializedName("state")
    private String state;
    
    @SerializedName("attributes")
    private Map<String, Object> attributes;
    
    @SerializedName("last_changed")
    private String lastChanged;
    
    @SerializedName("last_updated")
    private String lastUpdated;
    
    // 从 EntityRegistry 获取的额外信息
    private String areaId;
    private String deviceId;
    private String areaName;
    
    public HaEntity() {
    }
    
    public HaEntity(String entityId, String state, Map<String, Object> attributes) {
        this.entityId = entityId;
        this.state = state;
        this.attributes = attributes;
    }
    
    public String getEntityId() {
        return entityId;
    }
    
    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }
    
    public String getState() {
        return state;
    }
    
    public void setState(String state) {
        this.state = state;
    }
    
    public Map<String, Object> getAttributes() {
        return attributes;
    }
    
    public void setAttributes(Map<String, Object> attributes) {
        this.attributes = attributes;
    }
    
    public String getLastChanged() {
        return lastChanged;
    }
    
    public void setLastChanged(String lastChanged) {
        this.lastChanged = lastChanged;
    }
    
    public String getLastUpdated() {
        return lastUpdated;
    }
    
    public void setLastUpdated(String lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
    
    public String getAreaId() {
        return areaId;
    }
    
    public void setAreaId(String areaId) {
        this.areaId = areaId;
    }
    
    public String getDeviceId() {
        return deviceId;
    }
    
    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }
    
    public String getAreaName() {
        return areaName;
    }
    
    public void setAreaName(String areaName) {
        this.areaName = areaName;
    }
    
    /**
     * 获取实体的域（domain）
     * 例如：light.living_room -> light
     */
    public String getDomain() {
        if (entityId != null && entityId.contains(".")) {
            return entityId.split("\\.")[0];
        }
        return "";
    }
    
    /**
     * 获取友好名称
     */
    public String getFriendlyName() {
        if (attributes != null && attributes.containsKey("friendly_name")) {
            Object name = attributes.get("friendly_name");
            return name != null ? name.toString() : entityId;
        }
        return entityId;
    }
    
    /**
     * 判断实体是否处于开启状态
     */
    public boolean isOn() {
        return "on".equalsIgnoreCase(state);
    }
    
    @Override
    public String toString() {
        return "HaEntity{" +
                "entityId='" + entityId + '\'' +
                ", state='" + state + '\'' +
                ", friendlyName='" + getFriendlyName() + '\'' +
                ", areaName='" + areaName + '\'' +
                ", domain='" + getDomain() + '\'' +
                '}';
    }
}


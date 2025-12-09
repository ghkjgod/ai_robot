package com.example.visbotclient.model;

import com.ghkjgod.ha.model.HADevice;
import com.ghkjgod.ha.model.HaEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * 设备项数据模型
 * 包含设备信息和关联的实体列表
 */
public class DeviceItem {
    private HADevice device;
    private List<HaEntity> entities;
    private String areaName;
    private boolean expanded;

    public DeviceItem(HADevice device, List<HaEntity> entities, String areaName) {
        this.device = device;
        this.entities = entities != null ? entities : new ArrayList<>();
        this.areaName = areaName;
        this.expanded = false;
    }

    public HADevice getDevice() {
        return device;
    }

    public List<HaEntity> getEntities() {
        return entities;
    }

    public String getAreaName() {
        return areaName != null ? areaName : "无区域";
    }

    public boolean isExpanded() {
        return expanded;
    }

    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    public void toggleExpanded() {
        this.expanded = !this.expanded;
    }

    /**
     * 获取设备的主要类型
     */
    public String getPrimaryType() {
        if (entities.isEmpty()) {
            return "未知";
        }
        
        // 优先级：light > climate > fan > switch > sensor
        for (HaEntity entity : entities) {
            String domain = entity.getDomain();
            if ("light".equals(domain)) return "灯光";
            if ("climate".equals(domain)) return "空调";
            if ("fan".equals(domain)) return "风扇";
        }
        
        for (HaEntity entity : entities) {
            String domain = entity.getDomain();
            if ("switch".equals(domain)) return "开关";
            if ("cover".equals(domain)) return "窗帘";
        }
        
        return entities.get(0).getDomain();
    }

    /**
     * 获取设备图标
     */
    public String getIcon() {
        String type = getPrimaryType();
        switch (type) {
            case "灯光": return "💡";
            case "空调": return "❄️";
            case "风扇": return "🌀";
            case "开关": return "🔌";
            case "窗帘": return "🪟";
            case "sensor": return "📊";
            case "binary_sensor": return "🔔";
            default: return "📱";
        }
    }

    /**
     * 获取主要实体的状态
     */
    public String getMainState() {
        if (entities.isEmpty()) {
            return "unknown";
        }
        
        // 返回第一个可控制实体的状态
        for (HaEntity entity : entities) {
            String domain = entity.getDomain();
            if ("light".equals(domain) || "climate".equals(domain) || 
                "fan".equals(domain) || "switch".equals(domain)) {
                return entity.getState();
            }
        }
        
        return entities.get(0).getState();
    }

    /**
     * 判断设备是否在线/可用
     */
    public boolean isAvailable() {
        String state = getMainState();
        return !"unavailable".equals(state) && !"unknown".equals(state);
    }
}


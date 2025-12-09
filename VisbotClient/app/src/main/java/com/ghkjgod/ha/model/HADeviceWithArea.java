package com.ghkjgod.ha.model;

/**
 * 设备及其区域信息的组合模型
 * 用于返回设备列表时同时包含区域信息
 */
public class HADeviceWithArea {
    private HaEntity entity;
    private HAArea area;

    public HADeviceWithArea() {
    }

    public HADeviceWithArea(HaEntity entity, HAArea area) {
        this.entity = entity;
        this.area = area;
    }

    public HaEntity getEntity() {
        return entity;
    }

    public void setEntity(HaEntity entity) {
        this.entity = entity;
    }

    public HAArea getArea() {
        return area;
    }

    public void setArea(HAArea area) {
        this.area = area;
    }

    public String getEntityId() {
        return entity != null ? entity.getEntityId() : null;
    }

    public String getAreaName() {
        return area != null ? area.getName() : "未分配区域";
    }

    public String getAreaId() {
        return area != null ? area.getAreaId() : null;
    }

    public String getFriendlyName() {
        return entity != null ? entity.getFriendlyName() : null;
    }

    public String getState() {
        return entity != null ? entity.getState() : null;
    }

    @Override
    public String toString() {
        return "HADeviceWithArea{" +
                "entityId='" + getEntityId() + '\'' +
                ", friendlyName='" + getFriendlyName() + '\'' +
                ", state='" + getState() + '\'' +
                ", areaName='" + getAreaName() + '\'' +
                '}';
    }
}


package com.gameplatform.plugin.sdtd.extension;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 七日杀 WebDashboard 配置 Spec - M1 地图中心 iframe 嵌入。
 * <p>
 * 用户在 serverconfig 开启 WebDashboardEnabled=true 后,前端用此配置拼 iframe src。
 * </p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SdtdWebDashboardConfigSpec implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 关联实例 ID */
    private Long instanceId;

    /** WebDashboard 完整 URL(含协议端口),如 http://1.2.3.4:8080/
     *  <p>字段名对齐前端 MapCenterView(spec.dashboardUrl),勿改为 url。</p> */
    private String dashboardUrl;

    /** 是否启用(对齐前端 spec.enabled) */
    private Boolean enabled;

    /** 端口(冗余,便于运维查阅) */
    private Integer port;

    /** 是否启用密码(仅记录,实际鉴权由 WebDashboard 自身处理) */
    private Boolean passwordProtected;

    /** 显示名 */
    private String displayName;

    /** 备注 */
    private String note;
}

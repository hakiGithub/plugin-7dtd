package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.api.HostQueryService;
import com.gameplatform.plugin.api.HostResourceVO;
import com.gameplatform.plugin.api.HostVO;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * standalone 模式 HostQueryService 占位实现。
 * <p>
 * 真实场景下应改为: 读取本机 /proc/stat (Linux) 或 WMI (Windows),
 * 或对接主应用的 Host 数据库表(若共享 DB)。
 * 当前仅返回占位数据,使插件控制器能完成依赖注入并启动。
 * </p>
 */
@Service
public class StandaloneHostQueryService implements HostQueryService {

    @Override
    public HostResourceVO getHostResourceInfo(Long hostId) {
        HostResourceVO vo = new HostResourceVO();
        vo.setHostId(hostId);
        vo.setCpuUsage(0.0);
        vo.setMemoryUsed(0L);
        vo.setMemoryTotal(0L);
        vo.setDiskUsed(0L);
        vo.setDiskTotal(0L);
        vo.setNetworkIn(0.0);
        vo.setNetworkOut(0.0);
        return vo;
    }

    @Override
    public HostVO getHostById(Long hostId) {
        HostVO vo = new HostVO();
        vo.setId(hostId);
        vo.setName("standalone-host-" + hostId);
        vo.setIp("127.0.0.1");
        Map<String, Object> meta = new HashMap<>();
        meta.put("standalone", true);
        vo.setRuntimeMetadata(meta);
        return vo;
    }
}

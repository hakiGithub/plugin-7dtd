package com.gameplatform.plugin.sdtd.standalone.service.impl;

import com.gameplatform.plugin.service.HostQueryService;
import com.gameplatform.vo.HostResourceVO;
import com.gameplatform.vo.HostResourceVO.CpuInfo;
import com.gameplatform.vo.HostResourceVO.DiskInfo;
import com.gameplatform.vo.HostResourceVO.MemoryInfo;
import com.gameplatform.vo.HostResourceVO.NetworkInfo;
import com.gameplatform.vo.HostVO;
import org.springframework.stereotype.Service;

/**
 * standalone 模式 HostQueryService 占位实现。
 * <p>
 * 真实场景下应改为: 读取本机 /proc/stat (Linux) 或 WMI (Windows),
 * 或对接主应用的 Host 数据库表(若共享 DB)。
 * 当前仅返回占位数据,使插件控制器能完成依赖注入并启动。
 * </p>
 * <p>
 * 注意: 真实 {@link HostResourceVO} 使用嵌套的 CpuInfo / MemoryInfo / DiskInfo / NetworkInfo
 * 结构(非扁平字段),此处按真实结构构造占位数据。
 * </p>
 */
@Service
public class StandaloneHostQueryService implements HostQueryService {

    @Override
    public HostResourceVO getHostResourceInfo(Long hostId) {
        HostResourceVO vo = new HostResourceVO();

        CpuInfo cpu = new CpuInfo();
        cpu.setCores(4);
        cpu.setUsage(0.0);
        cpu.setModel("standalone-cpu");
        vo.setCpu(cpu);

        MemoryInfo mem = new MemoryInfo();
        mem.setTotal(8192L);
        mem.setUsed(0L);
        mem.setFree(8192L);
        mem.setUsage(0.0);
        vo.setMemory(mem);

        DiskInfo disk = new DiskInfo();
        disk.setTotal(102400L);
        disk.setUsed(0L);
        disk.setFree(102400L);
        disk.setUsage(0.0);
        vo.setDisk(disk);

        NetworkInfo net = new NetworkInfo();
        net.setRxBytes(0L);
        net.setTxBytes(0L);
        vo.setNetwork(net);

        return vo;
    }

    @Override
    public HostVO getHostById(Long hostId) {
        HostVO vo = new HostVO();
        vo.setId(hostId);
        vo.setName("standalone-host-" + hostId);
        vo.setIp("127.0.0.1");
        return vo;
    }
}

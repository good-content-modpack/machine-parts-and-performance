package com.goodcontent.machineparts.integration.eureka;

import com.goodcontent.machineparts.api.MachineSettings;

/** Server-owned baked record on the actual native Eureka block entity. */
public interface EurekaEngineData {
    MachineSettings manufacturing$getEngineSettings();
    void manufacturing$setEngineSettings(MachineSettings settings);
}

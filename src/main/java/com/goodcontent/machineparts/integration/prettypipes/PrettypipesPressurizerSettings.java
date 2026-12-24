package com.goodcontent.machineparts.integration.prettypipes;

import com.goodcontent.machineparts.api.MachineSettings;

/** Injected only into Pretty Pipes pressurizer block entities. */
public interface PrettypipesPressurizerSettings {
    MachineSettings betterManufacturing$getSettings();
    void betterManufacturing$setSettings(MachineSettings settings);
}

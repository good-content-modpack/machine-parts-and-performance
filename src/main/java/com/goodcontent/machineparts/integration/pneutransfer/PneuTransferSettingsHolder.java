package com.goodcontent.machineparts.integration.pneutransfer;

import com.goodcontent.machineparts.api.MachineSettings;

/** Implemented by the native block entities; no original parts are retained. */
public interface PneuTransferSettingsHolder {
    MachineSettings betterManufacturing$transferSettings();
    void betterManufacturing$setTransferSettings(MachineSettings settings);
}

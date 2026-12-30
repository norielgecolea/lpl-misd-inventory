package org.lpu.nors.codes.asset.inventory.service;

import java.time.LocalDate;
import org.lpu.nors.codes.asset.inventory.model.Asset;

public final class EndOfLife {

    private EndOfLife() {
    }

    public static int usefulLifeYears(Asset asset) {
        if (asset.getUsefulLifeYears() != null) {
            return asset.getUsefulLifeYears();
        }
        if (asset.getAssetType() != null) {
            return asset.getAssetType().getUsefulLifeYears();
        }
        return 5;
    }

    public static LocalDate date(Asset asset) {
        if (asset.getEolOn() != null) {
            return asset.getEolOn();
        }
        if (asset.getAcquiredOn() == null) {
            return null;
        }
        return asset.getAcquiredOn().plusYears(usefulLifeYears(asset));
    }
}

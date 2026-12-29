package org.lpu.nors.codes.asset.personnel.service;

import org.lpu.nors.codes.asset.organization.model.RecordSource;

/**
 * CSV and Excel imports may refresh a previous file import.
 * Directory records and locally created inventory records are reported as duplicates
 * so an import cannot overwrite them.
 */
public final class PersonnelImportPolicy {

    private PersonnelImportPolicy() {
    }

    public static boolean overwrites(RecordSource source) {
        return source == RecordSource.IMPORT;
    }
}

package org.lpu.nors.codes.asset.personnel.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.lpu.nors.codes.asset.organization.model.RecordSource;

class PersonnelImportPolicyTest {

    @Test
    void importRefreshesOnlyPreviousImports() {
        assertThat(PersonnelImportPolicy.overwrites(RecordSource.IMPORT)).isTrue();
        assertThat(PersonnelImportPolicy.overwrites(RecordSource.DIRECTORY)).isFalse();
        assertThat(PersonnelImportPolicy.overwrites(RecordSource.LOCAL)).isFalse();
    }
}

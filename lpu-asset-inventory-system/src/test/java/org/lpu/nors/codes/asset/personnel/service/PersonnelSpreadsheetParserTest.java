package org.lpu.nors.codes.asset.personnel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PersonnelSpreadsheetParserTest {

    @Test
    void readsQuotedCsvAndAliases() {
        String csv = """
                Employee ID,Full Name,Dept,Position,Email
                "E-1","Santos, Ana",MISD,Officer,ana@lpulaguna.edu.ph
                E-2,Reyes,Library,,
                """;
        var rows = PersonnelSpreadsheetParser.parse("people.csv", csv.getBytes(StandardCharsets.UTF_8));
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).employeeNo()).isEqualTo("E-1");
        assertThat(rows.get(0).name()).isEqualTo("Santos, Ana");
        assertThat(rows.get(0).department()).isEqualTo("MISD");
        assertThat(rows.get(0).email()).isEqualTo("ana@lpulaguna.edu.ph");
        assertThat(rows.get(1).position()).isEmpty();
    }

    @Test
    void rejectsAFileWithoutRequiredColumns() {
        byte[] csv = "name only\nAna\n".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> PersonnelSpreadsheetParser.parse("people.csv", csv))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("employeeNo");
    }

    @Test
    void readsNumericEmployeeIdsFromExcel() throws Exception {
        byte[] bytes;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet();
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("employeeNo");
            header.createCell(1).setCellValue("name");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue(1001);
            row.createCell(1).setCellValue("Cruz");
            workbook.write(output);
            bytes = output.toByteArray();
        }
        var rows = PersonnelSpreadsheetParser.parse("people.xlsx", bytes);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).employeeNo()).isEqualTo("1001");
        assertThat(rows.get(0).name()).isEqualTo("Cruz");
    }
}

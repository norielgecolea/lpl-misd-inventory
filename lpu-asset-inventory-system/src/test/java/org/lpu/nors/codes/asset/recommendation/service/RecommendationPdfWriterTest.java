package org.lpu.nors.codes.asset.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.organization.model.Department;
import org.lpu.nors.codes.asset.personnel.model.Personnel;
import org.lpu.nors.codes.asset.recommendation.model.Recommendation;
import org.lpu.nors.codes.asset.recommendation.model.RecommendationLine;
import org.lpu.nors.codes.asset.recommendation.model.RecommendationStatus;

class RecommendationPdfWriterTest {

    @Test
    void rendersAPdfDocument() {
        Department department = new Department();
        department.setName("MISD");
        UserAccount author = new UserAccount();
        author.setUsername("admin");
        Asset asset = new Asset();
        asset.setAssetTag("PC-001");
        asset.setCategory(AssetCategory.COMPUTER);
        asset.setDescription("Desktop system unit");
        Personnel personnel = new Personnel();
        personnel.setName("Ana Santos");
        personnel.setEmployeeNo("E-1");
        Recommendation recommendation = new Recommendation();
        recommendation.setRecommendationNo("REC-2026-00001");
        recommendation.setStatus(RecommendationStatus.ISSUED);
        recommendation.setDepartment(department);
        recommendation.setCreatedBy(author);
        recommendation.setPersonnel(personnel);
        recommendation.setPurpose("Assign a desktop to the new officer.");
        recommendation.setIssuedAt(Instant.parse("2026-12-07T02:00:00Z"));
        RecommendationLine line = new RecommendationLine();
        line.setLineNo(1);
        line.setAsset(asset);
        line.setRemarks("System unit");
        recommendation.setLines(List.of(line));

        byte[] pdf = new RecommendationPdfWriter("Asia/Manila").render(recommendation);

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(500);
    }
}

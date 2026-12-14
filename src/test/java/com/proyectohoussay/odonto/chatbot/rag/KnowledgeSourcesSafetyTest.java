package com.proyectohoussay.odonto.chatbot.rag;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnowledgeSourcesSafetyTest {
    @Test
    void loadsOnlyAllowedSourcesAndNeverPublishesInternalDoses(@org.junit.jupiter.api.io.TempDir java.nio.file.Path files) {
        var loader = new KnowledgeBaseLoader(null);
        org.springframework.test.util.ReflectionTestUtils.setField(loader, "managedDirectory", files.toString());
        org.springframework.test.util.ReflectionTestUtils.setField(loader, "defaultVersion", "1");
        org.springframework.test.util.ReflectionTestUtils.setField(loader, "approvedSources", "faq-clinica.md,protocolos-urgencia.md");
        loader.loadKnowledgeBase();
        assertFalse(loader.getApprovedDocuments().isEmpty());
        assertFalse(loader.getApprovedDocuments().stream().anyMatch(doc -> !"faq-clinica.md".equals(doc.getMetadata().get("source"))));
    }

    @Test
    void bundledKnowledgeRequiresExplicitApprovalBeforeIndexing() {
        assertFalse(KnowledgeBaseLoader.isApprovedBundledSource("faq-clinica.md", ""));
        assertFalse(KnowledgeBaseLoader.isApprovedBundledSource("protocolos-urgencia.md", null));
        assertFalse(KnowledgeBaseLoader.isApprovedBundledSource("precios-nomenclador.md", "   "));
        assertTrue(KnowledgeBaseLoader.isApprovedBundledSource("faq-clinica.md", "faq-clinica.md"));
        assertTrue(KnowledgeBaseLoader.isApprovedBundledSource("precios-nomenclador.md",
                "especialidades-servicios.md, precios-nomenclador.md"));
        assertFalse(KnowledgeBaseLoader.isApprovedBundledSource("faq-clinica.md",
                "faq-clinica.md.backup"));
    }
}

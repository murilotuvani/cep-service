package br.com.cep.ingestion.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class DneFileTest {

    @Test
    void recognizesBaseAndDelta() {
        var base = DneFile.of(Path.of("eDNE_Basico_25012.zip")).orElseThrow();
        var delta = DneFile.of(Path.of("eDNE_Delta_Basico_26031.zip")).orElseThrow();

        assertEquals(DneFile.Kind.BASE, base.kind());
        assertEquals("25012", base.version());
        assertEquals(DneFile.Kind.DELTA, delta.kind());
        assertEquals("26031", delta.version());
    }

    @Test
    void ignoresOtherFiles() {
        assertTrue(DneFile.of(Path.of("20200627cnpjLatLong.sql")).isEmpty());
        assertTrue(DneFile.of(Path.of("eDNE_Master_25012.zip")).isEmpty());
    }
}

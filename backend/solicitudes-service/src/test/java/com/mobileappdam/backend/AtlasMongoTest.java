package com.mobileappdam.backend;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class AtlasMongoTest {
    @Test
    void permiteUriDeAtlasConBaseExplicitaOSinRuta() {
        assertDoesNotThrow(() -> AtlasMongo.validar(
                "mongodb+srv://cluster.example.invalid/mobileappdam_009d", "mobileappdam_009d"));
        assertDoesNotThrow(() -> AtlasMongo.validar(
                "mongodb+srv://cluster.example.invalid/?retryWrites=true", "mobileappdam_009d"));
    }

    @Test
    void rechazaDistintaBaseEnLaConfiguracionOEnLaUri() {
        assertThrows(IllegalStateException.class, () -> AtlasMongo.validar(
                "mongodb+srv://cluster.example.invalid/", "otra_base"));
        assertThrows(IllegalStateException.class, () -> AtlasMongo.validar(
                "mongodb+srv://cluster.example.invalid/otra_base", "mobileappdam_009d"));
    }

    @Test
    void rechazaFaltaDeUriYNoIncluyeSuValorEnElError() {
        assertThrows(IllegalStateException.class, () -> AtlasMongo.validar("", "mobileappdam_009d"));
        var error = assertThrows(IllegalStateException.class, () -> AtlasMongo.validar(
                "mongodb+srv://dato-ficticio@cluster.example.invalid/%%", "mobileappdam_009d"));
        assertFalse(error.getMessage().contains("dato-ficticio"));
    }
}

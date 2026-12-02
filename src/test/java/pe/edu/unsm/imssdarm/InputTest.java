package pe.edu.unsm.imssdarm;

import java.util.List;
import org.junit.jupiter.api.Test;
import pe.edu.unsm.imssdarm.exception.ApiError;

import static org.junit.jupiter.api.Assertions.*;
import static pe.edu.unsm.imssdarm.util.Input.*;

class InputTest {
    @Test
    void protectsAgainstUnexpectedWritableFields() {
        assertThrows(ApiError.class,() -> allow(map("nombre","Ana","activo",true),"nombre"));
    }

    @Test
    void sameMemberCannotBeListedTwiceInATransfer() {
        assertThrows(ApiError.class,() -> ids(map("feligreses",List.of("5",5)),"feligreses",250));
        assertEquals(List.of(5L,8L),ids(map("feligreses",List.of(5,8)),"feligreses",250));
    }

    @Test
    void staleEditReturnsAConflict() {
        var ex=assertThrows(ApiError.class,() -> requireVersion(map("version_fila",1),map("version_fila",2)));
        assertEquals(409,ex.getStatus());
    }
}

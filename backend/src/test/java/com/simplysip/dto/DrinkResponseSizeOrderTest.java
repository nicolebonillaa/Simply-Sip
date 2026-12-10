package com.simplysip.dto;

import com.simplysip.model.Drink;
import com.simplysip.model.DrinkSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DrinkResponseSizeOrderTest {
    private static DrinkSize size(String name, Double ounces) {
        DrinkSize size = new DrinkSize();
        size.setSizeName(name);
        size.setOunces(ounces);
        return size;
    }

    private static List<String> orderedNames(DrinkSize... sizes) {
        Drink drink = new Drink();
        for (DrinkSize size : sizes) drink.addSize(size);
        return new DrinkResponse(drink).getSizes().stream()
                .map(DrinkResponse.DrinkSizeView::getSizeName).toList();
    }

    @Test
    void sortsKnownVolumesBeforeAlphabeticalNames() {
        assertEquals(List.of("Regular", "Large"),
                orderedNames(size("Large", 21.0), size("Regular", 16.0)));
        assertEquals(List.of("16 oz", "Standard"),
                orderedNames(size("Standard", null), size("16 oz", null)));
    }

    @Test
    void sortsNamedSizesWhenVolumeIsUnknown() {
        assertEquals(List.of("Small", "Regular", "Medium", "Large", "Extra Large"),
                orderedNames(size("Large", null), size("Medium", null),
                        size("Extra Large", null), size("Regular", null), size("Small", null)));
    }
}

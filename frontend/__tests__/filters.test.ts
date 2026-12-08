import type { Drink, DrinkSize } from "../src/types";
import { CSUN } from "../src/data/mapData";
import {
  DEFAULT_FILTERS,
  applyFilters,
  selectDisplaySize,
  toDrinkParams,
} from "../src/utils/filters";

const small: DrinkSize = {
  id: 1, sizeName: "Small", ounces: 12, price: 4,
  nutritionFacts: { id: 1, calories: 100, sugar: 10, caffeine: null },
};
const large: DrinkSize = {
  id: 2, sizeName: "Large", ounces: 20, price: 8,
  nutritionFacts: { id: 2, calories: 350, sugar: 40, caffeine: null },
};

function drink(id: number, sizes: DrinkSize[]): Drink {
  return {
    id, name: `Drink ${id}`, category: "Coffee", tags: null,
    location: { id, name: "Near CSUN", cafeName: "Near CSUN", locationName: "Near CSUN",
      address: "", latitude: CSUN.latitude, longitude: CSUN.longitude,
      createdAt: "", updatedAt: "" },
    sizes, price: sizes[0]?.price ?? null,
    nutritionFacts: sizes[0]?.nutritionFacts ?? null,
    allergensKnown: false, allergens: [], milkTypes: [], syrupTypes: [],
    createdAt: "", updatedAt: "",
  };
}

test("sends CSUN radius even when the slider is unset", () => {
  expect(toDrinkParams("", DEFAULT_FILTERS)).toMatchObject({
    lat: CSUN.latitude, lng: CSUN.longitude, maxDistance: 2,
  });
});

test("uses phone coordinates for the request and distance filter when selected", () => {
  const phone = { latitude: CSUN.latitude + 0.05, longitude: CSUN.longitude };
  const nearby = drink(5, [small]);
  nearby.location!.latitude = phone.latitude;
  expect(toDrinkParams("", DEFAULT_FILTERS, phone)).toMatchObject({
    lat: phone.latitude, lng: phone.longitude, maxDistance: 2,
  });
  expect(applyFilters([nearby], DEFAULT_FILTERS, CSUN)).toEqual([]);
  expect(applyFilters([nearby], DEFAULT_FILTERS, phone)).toEqual([nearby]);
});

test("all limits must match one size", () => {
  const filters = { ...DEFAULT_FILTERS, maxCalories: 200, minPrice: 7 };
  expect(applyFilters([drink(1, [small, large])], filters, CSUN)).toEqual([]);
});

test("sort and card use the same qualifying size", () => {
  const candidate = drink(1, [large, small]);
  const other = drink(2, [{ ...small, id: 3, price: 6 }]);
  const filters = { ...DEFAULT_FILTERS, maxCalories: 200, sort: ["price" as const] };
  expect(selectDisplaySize(candidate, filters)?.id).toBe(small.id);
  expect(applyFilters([other, candidate], filters, CSUN).map((d) => d.id)).toEqual([1, 2]);
});

test("default two mile radius excludes distant drinks", () => {
  const far = drink(3, [small]);
  far.location!.latitude = CSUN.latitude + 0.05;
  expect(applyFilters([far], DEFAULT_FILTERS, CSUN)).toEqual([]);
});

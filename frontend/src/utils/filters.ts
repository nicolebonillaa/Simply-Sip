import type { Drink, DrinkParams, DrinkSize, Filters, SortKey } from "../types";
import { CSUN } from "../data/mapData";

export const FILTER_LIMITS = {
  calories: { min: 0, max: 600, step: 10 },
  sugar: { min: 0, max: 70, step: 1 },
  price: { min: 0, max: 20, step: 1 },
  distance: { min: 0.25, max: 2, step: 0.25 },
} as const;

export const SORT_OPTIONS: {
  key: SortKey;
  label: string;
  short: string;
}[] = [
  {
    key: "calories",
    label: "Calories: low to high",
    short: "Calories",
  },
  {
    key: "sugar",
    label: "Sugar: low to high",
    short: "Sugar",
  },
  {
    key: "price",
    label: "Price: low to high",
    short: "Price",
  },
  {
    key: "distance",
    label: "Distance: nearest first",
    short: "Distance",
  },
];

export const DEFAULT_FILTERS: Filters = {
  sort: [],
  vegan: false,
  vegetarian: false,
  dairyFree: false,
  glutenFree: false,
  maxCalories: null,
  maxSugar: null,
  minPrice: null,
  maxPrice: null,
  maxDistance: null,
  allergens: [],
  milkTypes: [],
};

export const ALLERGEN_OPTIONS = [
  "Peanuts",
  "Tree nuts",
  "Soy",
  "Eggs",
  "Wheat",
];

export const MILK_OPTIONS = [
  "Whole",
  "2%",
  "Skim",
  "Oat",
  "Almond",
  "Soy",
  "Coconut",
];

export function priceLabel(
  min: number | null,
  max: number | null,
): string {
  if (min !== null && max !== null) return `$${min}–$${max}`;
  if (min !== null) return `$${min}+`;
  if (max !== null) return `≤ $${max}`;
  return "";
}

export function countActiveFilters(filters: Filters): number {
  return [
    filters.sort.length > 0,
    filters.vegan ||
      filters.vegetarian ||
      filters.dairyFree ||
      filters.glutenFree,
    filters.maxCalories !== null,
    filters.maxSugar !== null,
    filters.allergens.length > 0,
    filters.milkTypes.length > 0,
    filters.minPrice !== null || filters.maxPrice !== null,
    filters.maxDistance !== null,
  ].filter(Boolean).length;
}

export function describeFilters(filters: Filters): string[] {
  const tags: string[] = [];

  if (filters.sort.length) {
    const names = SORT_OPTIONS
      .filter((option) => filters.sort.includes(option.key))
      .map((option) => option.short);

    tags.push(`Sorted: ${names.join(", ")}`);
  }

  if (filters.vegan) tags.push("Vegan");
  if (filters.vegetarian) tags.push("Vegetarian");
  if (filters.dairyFree) tags.push("Dairy-free");
  if (filters.glutenFree) tags.push("Gluten-free");

  if (filters.maxCalories !== null) {
    tags.push(`≤ ${filters.maxCalories} cal`);
  }

  if (filters.maxSugar !== null) {
    tags.push(`≤ ${filters.maxSugar} g sugar`);
  }

  const price = priceLabel(filters.minPrice, filters.maxPrice);

  if (price) tags.push(price);

  if (filters.maxDistance !== null) {
    tags.push(`≤ ${filters.maxDistance} mi`);
  }

  filters.allergens.forEach((allergen) => {
    tags.push(`No ${allergen.toLowerCase()}`);
  });

  filters.milkTypes.forEach((milk) => {
    tags.push(`${milk} milk`);
  });

  return tags;
}

type AnySpot = Record<string, any>;

const toNumber = (value: unknown): number | null => {
  if (typeof value === "number" && Number.isFinite(value)) {
    return value;
  }

  if (typeof value === "string") {
    const number = parseFloat(value);
    return Number.isFinite(number) ? number : null;
  }

  return null;
};

// A size must meet every selected limit. Reuse this for filtering and display.
export function sizeMatchesFilters(size: DrinkSize, filters: Filters): boolean {
  const calories = toNumber(size.nutritionFacts?.calories);
  const sugar = toNumber(size.nutritionFacts?.sugar);
  const price = toNumber(size.price);
  return (
    (filters.maxCalories === null || (calories !== null && calories <= filters.maxCalories)) &&
    (filters.maxSugar === null || (sugar !== null && sugar <= filters.maxSugar)) &&
    (filters.minPrice === null || (price !== null && price >= filters.minPrice)) &&
    (filters.maxPrice === null || (price !== null && price <= filters.maxPrice))
  );
}

const hasSizeLimits = (filters: Filters) =>
  filters.maxCalories !== null || filters.maxSugar !== null ||
  filters.minPrice !== null || filters.maxPrice !== null;

const sizeValue = (size: DrinkSize, sort: SortKey): number => {
  const raw = sort === "calories" ? size.nutritionFacts?.calories
    : sort === "sugar" ? size.nutritionFacts?.sugar : size.price;
  return toNumber(raw) ?? Number.POSITIVE_INFINITY;
};

export function selectDisplaySize(drink: Drink, filters: Filters): DrinkSize | null {
  const matching = drink.sizes.filter((size) => sizeMatchesFilters(size, filters));
  if (!matching.length) return null;
  const firstSizeSort = SORT_OPTIONS.find((option) =>
    filters.sort.includes(option.key) &&
    (option.key === "calories" || option.key === "sugar" || option.key === "price"),
  )?.key;
  if (!firstSizeSort) return matching[0];
  return matching.reduce((best, size) =>
    sizeValue(size, firstSizeSort) < sizeValue(best, firstSizeSort) ? size : best);
}

const normalize = (value: string) =>
  value.trim().toLowerCase().replace(/[\s_-]+/g, "");

const toList = (value: unknown): string[] | null => {
  if (!Array.isArray(value)) return null;

  return value.flatMap((item: unknown) => {
    if (typeof item === "string") {
      return [normalize(item)];
    }

    if (
      item &&
      typeof item === "object" &&
      "name" in item &&
      typeof item.name === "string"
    ) {
      return [normalize(item.name)];
    }

    return [];
  });
};

export interface LatLng {
  latitude: number;
  longitude: number;
}

const milesBetween = (a: LatLng, b: LatLng): number => {
  const rad = (degrees: number) => (degrees * Math.PI) / 180;
  const dLat = rad(b.latitude - a.latitude);
  const dLon = rad(b.longitude - a.longitude);

  const h =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(rad(a.latitude)) *
      Math.cos(rad(b.latitude)) *
      Math.sin(dLon / 2) ** 2;

  return 3958.8 * 2 * Math.asin(Math.sqrt(h));
};

const parseTags = (value: unknown): string[] | null => {
  if (Array.isArray(value)) value = value.join(",");
  if (typeof value !== "string") return null;

  return value
    .split(/[,;|]/)
    .map((tag) => normalize(tag))
    .filter(Boolean);
};

export function getSpotFacts(
  spot: AnySpot,
  userLocation?: LatLng | null,
) {
  const nutrition = spot.nutritionFacts ?? {};
  const location = spot.location ?? spot;

  const hasCoords =
    typeof location?.latitude === "number" &&
    typeof location?.longitude === "number";

  return {
    calories: toNumber(nutrition.calories ?? spot.calories),
    sugar: toNumber(nutrition.sugar ?? spot.sugar),
    price: toNumber(spot.price),
    distance:
      userLocation && hasCoords
        ? milesBetween(userLocation, location)
        : toNumber(spot.distance),
    rating: toNumber(spot.rating),
    dietary: parseTags(spot.tags ?? spot.dietary),
    // Unknown allergens must not be treated as an allergen-free drink.
    allergens:
      spot.allergensKnown === false
        ? null
        : toList(spot.allergens),
    milkTypes: toList(spot.milkTypes),
  };
}

const DIET_KEYS = [
  "vegan",
  "vegetarian",
  "dairyFree",
  "glutenFree",
] as const;

export function applyFilters<T extends AnySpot>(
  spots: T[],
  filters: Filters,
  userLocation?: LatLng | null,
): T[] {
  const filtered = spots.filter((spot) => {
    const facts = getSpotFacts(spot, userLocation);

    const variants: AnySpot[] =
      Array.isArray(spot.sizes) && spot.sizes.length
        ? spot.sizes
        : [spot];

    if (hasSizeLimits(filters) && !variants.some((size) => sizeMatchesFilters(size as DrinkSize, filters))) {
      return false;
    }

    if (
      facts.distance === null ||
      facts.distance > (filters.maxDistance ?? FILTER_LIMITS.distance.max)
    ) {
      return false;
    }

    for (const key of DIET_KEYS) {
      if (
        filters[key] &&
        !(facts.dietary ?? []).includes(key.toLowerCase())
      ) {
        return false;
      }
    }

    if (filters.allergens.length) {
      if (facts.allergens === null) return false;

      if (
        filters.allergens.some((allergen) =>
          facts.allergens!.includes(normalize(allergen)),
        )
      ) {
        return false;
      }
    }

    if (filters.milkTypes.length) {
      if (facts.milkTypes === null) return false;

      if (
        !filters.milkTypes.some((milk) =>
          facts.milkTypes!.includes(normalize(milk)),
        )
      ) {
        return false;
      }
    }

    return true;
  });

  if (!filters.sort.length) return filtered;

  const order = SORT_OPTIONS
    .filter((option) => filters.sort.includes(option.key))
    .map((option) => option.key);

  const value = (spot: AnySpot, key: SortKey): number => {
    const facts = getSpotFacts(spot, userLocation);

    const selectedSize = Array.isArray(spot.sizes) && spot.sizes.length
      ? selectDisplaySize(spot as Drink, filters) : null;
    const result = key === "calories" ? (selectedSize ? selectedSize.nutritionFacts?.calories : facts.calories)
      : key === "sugar" ? (selectedSize ? selectedSize.nutritionFacts?.sugar : facts.sugar)
      : key === "price" ? (selectedSize ? selectedSize.price : facts.price)
      : key === "distance" ? facts.distance
      : facts.rating !== null ? -facts.rating : null;

    return result == null
      ? Number.POSITIVE_INFINITY
      : result;
  };

  return filtered.slice().sort((a, b) => {
    for (const key of order) {
      const difference = value(a, key) - value(b, key);

      if (difference !== 0 && !Number.isNaN(difference)) {
        return difference;
      }
    }

    return 0;
  });
}

export function supportedFilters(filters: Filters): Filters {
  return {
    ...filters,
    sort: filters.sort.filter(
      (key) =>
        key === "calories" ||
        key === "sugar" ||
        key === "price" ||
        key === "distance",
    ),
  };
}

export function toDrinkParams(
  query: string,
  filters: Filters,
  origin: LatLng = CSUN,
): DrinkParams {
  return {
    q: query.trim() || undefined,
    lat: origin.latitude,
    lng: origin.longitude,
    maxDistance: filters.maxDistance ?? FILTER_LIMITS.distance.max,
    maxCalories: filters.maxCalories ?? undefined,
    maxSugar: filters.maxSugar ?? undefined,
    minPrice: filters.minPrice ?? undefined,
    maxPrice: filters.maxPrice ?? undefined,
    excludeAllergens: filters.allergens.length
      ? filters.allergens.join(",")
      : undefined,
    includeUnknownAllergens: filters.allergens.length
      ? false
      : undefined,
  };
}

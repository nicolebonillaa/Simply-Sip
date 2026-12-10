export interface Allergen {
  id: number;
  name: string;
}

export interface Drink {
  id: number;
  name: string;
  imageUrl?: string | null;
  category: string;
  tags: string | null;
  price?: number | null;
  milkTypes?: string[];
  syrupTypes?: string[];
  allergens?: string[];
  location: Location | null;
  nutritionFacts: NutritionFacts | null;
  sizes: DrinkSize[];
  allergensKnown: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface DrinkSize {
  id: number;
  sizeName: string;
  ounces: number | null;
  price: number | null;
  nutritionFacts: NutritionFacts | null;
}

export interface DrinkParams {
  q?: string;
  lat?: number;
  lng?: number;
  maxDistance?: number;
  category?: string;
  locationId?: number;
  maxCalories?: number;
  maxSugar?: number;
  maxCaffeine?: number;
  minPrice?: number;
  maxPrice?: number;
  tag?: string;
  excludeAllergens?: string;
  milkTypes?: string;
  includeUnknownAllergens?: boolean;
}

export interface Location {
  id: number;
  name: string;
  imageUrl?: string | null;
  address: string;
  cafeName: string | null;
  locationName: string | null;
  latitude: number;
  longitude: number;
  createdAt: string;
  updatedAt: string;
}

export interface NutritionFacts {
  id: number;
  calories: number | null;
  sugar: number | null;
  caffeine: number | null;
  totalFatG?: number | null;
  cholesterolMg?: number | null;
  sodiumMg?: number | null;
  carbsG?: number | null;
  proteinG?: number | null;
}

export interface User {
  id: number;
  name: string;
  username?: string | null;
  signInMethod?: "password" | "google";
  email: string;
  photoUrl?: string | null;
  createdAt: string;
  updatedAt: string;
  favorites?: Favorite[];
}

export interface UpdateUserRequest {
  name?: string;
  email?: string;
  password?: string;
}

export interface Favorite {
  id: {
    userId: number;
    drinkId: number;
  };
  user: User;
  drink: Drink;
  dateAdded: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export type SortKey =
  | "calories"
  | "sugar"
  | "price"
  | "distance"
  | "rating";

export interface Filters {
  sort: SortKey[];

  vegan: boolean;
  vegetarian: boolean;
  dairyFree: boolean;
  glutenFree: boolean;

  maxCalories: number | null;
  maxSugar: number | null;
  minPrice: number | null;
  maxPrice: number | null;
  maxDistance: number | null;

  allergens: string[];
  milkTypes: string[];
}

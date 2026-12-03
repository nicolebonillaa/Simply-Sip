import api from "./api";
import {
  normalizeDrink,
  resolveImageUrl,
  type ApiDrink,
} from "./normalizeApi";
import type { Drink } from "../types";

interface ApiScoredDrink {
  drink: ApiDrink;
  score: number;
  distanceMiles: number | null;
  reasons: string[];
}

interface ApiCafeRecommendation {
  locationId: number;
  name: string;
  address: string | null;
  imageUrl: string | null;
  distanceMiles: number | null;
  score: number;
}

interface ApiHomeRecommendations {
  drinks: ApiScoredDrink[];
  cafes: ApiCafeRecommendation[];
  personalized: boolean;
}

export interface RecommendedDrink {
  drink: Drink;
  reasons: string[];
}

export interface RecommendedCafe {
  id: number;
  name: string;
  imageUrl: string | null;
}

export interface HomeRecommendations {
  drinks: RecommendedDrink[];
  cafes: RecommendedCafe[];
  personalized: boolean;
}

export async function getHomeRecommendations(
  token: string | null,
): Promise<HomeRecommendations> {
  const response = await api.get<ApiHomeRecommendations>(
    "/api/recommendations/home",
    token
      ? { headers: { Authorization: `Bearer ${token}` } }
      : undefined,
  );

  return {
    personalized: response.data.personalized,
    drinks: response.data.drinks.map((item) => ({
      drink: normalizeDrink(item.drink),
      reasons: item.reasons ?? [],
    })),
    cafes: response.data.cafes.map((cafe) => ({
      id: cafe.locationId,
      name: cafe.name,
      imageUrl: resolveImageUrl(cafe.imageUrl),
    })),
  };
}
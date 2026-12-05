import api from "./api";

export type DrinkReview = {
  id: number;
  drinkId: number | null;
  locationId: number | null;
  username: string;
  rating: number;
  feedback: string | null;
  createdAt: string | null;
  updatedAt: string | null;
};

export async function getDrinkReviews(
  drinkId: number,
): Promise<DrinkReview[]> {
  const response = await api.get<DrinkReview[]>(
    `/api/reviews/drinks/${drinkId}`,
  );
  return response.data;
}

export async function createDrinkReview(
  drinkId: number,
  rating: number,
  feedback: string,
  token: string,
): Promise<DrinkReview> {
  const response = await api.post<DrinkReview>(
    "/api/reviews",
    {
      drinkId,
      rating,
      feedback: feedback || null,
    },
    {
      headers: { Authorization: `Bearer ${token}` },
    },
  );
  return response.data;
}
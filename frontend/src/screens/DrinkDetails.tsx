//  DrinkDetails.tsx
//  Created by Faith Hill on 10/22/26.

import React, { useEffect, useMemo, useState } from "react";
import {
    ActivityIndicator, Alert, Linking, Platform, Pressable,
    ScrollView, StyleSheet, Text, View
} from "react-native";
import CafeDrinkImage from "../components/CafeDrinkImage";
import ReviewsSection from "../components/ReviewsSection";

import { Theme, useTheme } from "../theme/ThemeProvider";
import { useRoute, useNavigation, type RouteProp } from "@react-navigation/native";
import { SafeAreaView } from "react-native-safe-area-context";
import { Ionicons } from "@expo/vector-icons";
import { isAxiosError } from "axios";
import { distanceInMiles } from "../data/mapData";
import { useDeviceLocation } from "../location/DeviceLocationContext";
import { getDrinkById } from "../services/drinks";
import { createDrinkReview, getDrinkReviews, type DrinkReview } from "../services/reviews";
import { useAuth } from "../auth/AuthContext";
import { useFavorites } from "../favorites/FavoritesContext";
import type { Drink } from "../types";
import { openDirections } from "../utils/directions";

const formatNutrition = (value: number | null | undefined, unit: string) =>
{
    if (value == null || !Number.isFinite(value) ||value < 0)
    {
        return "Not provided";
    }
    return `${value} ${unit}`;
};

const formatSizeLabel = (sizeName: string, ounces?: number | null) => {
    if (ounces == null) return sizeName;
    // Skip the oz suffix if the name already includes it, e.g. "16 oz"
    const alreadyHasOz = new RegExp(`\\b${ounces}\\s*oz\\b`, "i").test(sizeName);
    return alreadyHasOz ? sizeName : `${sizeName} · ${ounces} oz`;
};
type DrinkDetailsRoute = RouteProp<{ DrinkDetails: { drinkId: number } }, "DrinkDetails">;

export default function DrinkDetails() {
    const { theme } = useTheme();
    const { coords } = useDeviceLocation();
    const styles = useMemo(() => makeStyles(theme), [theme]);
    const { status, token } = useAuth();
    const { drinks: favoriteDrinks, loading: favoritesLoading, error: favoritesError, pendingDrinkIds, toggleDrink } = useFavorites();
    const [selectedMilk, setSelectedMilk] = useState<string | null>(null);
    const [selectedSizeId, setSelectedSizeId] = useState<number | null>(null);
    const [showNutrition, setShowNutrition] = useState(false);
    const [reviews, setReviews] = useState<DrinkReview[]>([]);
    const [reviewsLoading, setReviewsLoading] = useState(true);
    const [reviewsError, setReviewsError] = useState(false);
    const [reviewRetry, setReviewRetry] = useState(0);
    const [savingReview, setSavingReview] = useState(false);
    const [pressedDrink, setPressedDrink] = useState<Drink | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<"not-found" | "network" | null>(null);
    const [retry, setRetry] = useState(0);

    const route = useRoute<DrinkDetailsRoute>();
    const navigation = useNavigation<any>();
    const drinkId = route.params?.drinkId;
    const isLiked = favoriteDrinks.some(item => item.drink?.id === drinkId);
    const savingFavorite = pendingDrinkIds.includes(drinkId);

    async function onFavoritePress() {
        if (status !== "signedIn" || !token) {
            Alert.alert("Log in to save drinks", "Sign in from Profile to keep your favorites.");
            return;
        }
        if (favoritesLoading) return;
        if (favoritesError) {
            Alert.alert("Favorites unavailable", "Open Favorites and try loading them again.");
            return;
        }
        try { await toggleDrink(drinkId); }
        catch { Alert.alert("Unable to update favorite", "Please try again."); }
    }

    useEffect(() => {
        let active = true;

        async function load() {
            setLoading(true);
            setError(null);
            setPressedDrink(null);
            setSelectedMilk(null);
            setSelectedSizeId(null);
            setShowNutrition(false);

            if (typeof drinkId !== "number" || !Number.isInteger(drinkId) || drinkId <= 0) {
                setError("not-found");
                setLoading(false);
                return;
            }

            try {
                const drink = await getDrinkById(drinkId);
                if (active) setPressedDrink(drink);
            } catch (cause) {
                if (active) {
                    setError(
                        isAxiosError(cause) && cause.response?.status === 404
                            ? "not-found"
                            : "network"
                    );
                }
            } finally {
                if (active) setLoading(false);
            }
        }

        void load();
        return () => { active = false; };
    }, [drinkId, retry]);

    useEffect(() => {
        let active = true;
        if (typeof drinkId !== "number" || !Number.isInteger(drinkId) || drinkId <= 0) {
            setReviews([]);
            setReviewsLoading(false);
            return;
        }

        setReviews([]);
        setReviewsLoading(true);
        setReviewsError(false);
        getDrinkReviews(drinkId)
            .then(items => { if (active) setReviews(items); })
            .catch(() => { if (active) setReviewsError(true); })
            .finally(() => { if (active) setReviewsLoading(false); });

        return () => { active = false; };
    }, [drinkId, reviewRetry]);

    const location = pressedDrink?.location;
    const selectedSize =
        pressedDrink?.sizes.find(size => size.id === selectedSizeId)
        ?? pressedDrink?.sizes[0];
    const nutrition = selectedSize?.nutritionFacts ?? null;
    const hasCoordinates =
        location &&
        Number.isFinite(location.latitude) &&
        Number.isFinite(location.longitude);
    const distance =
        hasCoordinates && location && coords ? distanceInMiles(coords, location) : null;

    const average = reviews.length
        ? (reviews.reduce((total, item) => total + item.rating, 0) / reviews.length).toFixed(1)
        : null;

    async function addReview(rating: number, feedback: string): Promise<boolean> {
        if (status !== "signedIn" || !token) {
            Alert.alert("Log in to rate drinks", "Sign in from Profile to leave a review.");
            return false;
        }
        if (savingReview) return false;
        setSavingReview(true);
        try {
            const saved = await createDrinkReview(drinkId, rating, feedback, token);
            setReviews(current => [saved, ...current]);
            Alert.alert("Review posted", "Thanks for rating this drink.");
            return true;
        } catch (cause) {
            if (isAxiosError(cause) && cause.response?.status === 409) {
                Alert.alert("Already reviewed", "You can leave one review per drink.");
            } else {
                Alert.alert("Couldn’t post review", "Please try again.");
            }
            return false;
        } finally {
            setSavingReview(false);
        }
    }

    return (
        <SafeAreaView style={styles.safeArea}>
            <ScrollView contentContainerStyle={[
                styles.scrollContainer,
                (loading || !!error || !pressedDrink) && styles.fullHeight,
            ]}>
                <Pressable
                    onPress={() => navigation.goBack()}
                    style={styles.backButton}
                >
                    <Ionicons name="arrow-back" size={22} color={theme.text} />
                </Pressable>

                {loading ? (
                    <View style={styles.stateArea}>
                        <ActivityIndicator
                            size="large"
                            color={theme.icon}
                            accessibilityLabel="Loading drink details"
                        />
                        <Text style={styles.stateTitle}>Loading drink details</Text>
                        <Text style={styles.stateMessage}>Getting this drink ready for you…</Text>
                    </View>
                ) : error || !pressedDrink ? (
                    <View style={styles.stateArea}>
                        <View style={styles.stateIcon}>
                            <Ionicons
                                name={error === "not-found" ? "cafe-outline" : "cloud-offline-outline"}
                                size={38}
                                color={theme.icon}
                            />
                        </View>
                        <Text style={styles.stateTitle} accessibilityRole="alert">
                            {error === "not-found" ? "Drink not found" : "Drink details unavailable"}
                        </Text>
                        <Text style={styles.stateMessage}>
                            {error === "not-found"
                                ? "This drink isn’t available in Simply Sip."
                                : "We couldn’t load this drink right now. Please try again."}
                        </Text>
                        {error === "network" && (
                            <Pressable
                                style={styles.retryButton}
                                onPress={() => setRetry(value => value + 1)}
                                accessibilityRole="button"
                                accessibilityLabel="Try loading drink details again"
                            >
                                <Text style={styles.retryButtonText}>Try again</Text>
                            </Pressable>
                        )}
                    </View>                ) : (
                    <View style={styles.card}>
                        <CafeDrinkImage
                            uri={pressedDrink.imageUrl}
                            style={styles.imagePlaceholder}
                            label={`${pressedDrink.name} photo`}
                            iconSize={40}
                            />

                        <View style={styles.titleRow}>
                            <Text style={styles.titleText}>
                                {pressedDrink.name}
                            </Text>
                            <Pressable
                                onPress={() => { void onFavoritePress(); }}
                                disabled={savingFavorite || (status === "signedIn" && favoritesLoading)}
                                style={styles.likeButton}
                                accessibilityRole="button"
                                accessibilityLabel={
                                    isLiked
                                        ? "Remove drink from favorites"
                                        : "Save drink to favorites"
                                }
                            >
                                <Ionicons
                                    name={isLiked ? "heart" : "heart-outline"}
                                    size={24}
                                    color={isLiked ? theme.icon : theme.text}
                                />
                            </Pressable>
                        </View>

                        <View style={styles.metaRow}>
                            <Text style={styles.locationText}>
                                {location?.name ?? "Café not listed"}
                                {distance !== null
                                    ? ` | ${distance.toFixed(1)} mi away`
                                    : ""}
                            </Text>
                            {selectedSize?.price != null && (
                                <Text style={styles.price}>
                                    ${selectedSize.price.toFixed(2)}
                                </Text>
                            )}
                        </View>

                        {!reviewsLoading && !reviewsError && (
                            <View
                                style={styles.ratingLine}
                                accessible
                                accessibilityLabel={
                                    average
                                        ? `${average} out of 5 stars, ${reviews.length} ${reviews.length === 1 ? "rating" : "ratings"}`
                                        : "No ratings yet"
                                }
                            >
                                <Text style={[styles.ratingLineStar, !average && styles.ratingLineStarOff]}>★</Text>
                                {average ? (
                                    <>
                                        <Text style={styles.ratingLineValue}>{average}</Text>
                                        <Text style={styles.ratingLineText}>
                                            · {reviews.length} {reviews.length === 1 ? "rating" : "ratings"}
                                        </Text>
                                    </>
                                ) : (
                                    <Text style={styles.ratingLineText}>No ratings yet</Text>
                                )}
                            </View>
                        )}

                        <Text style={styles.nutritionTitle}>Size</Text>
                        {pressedDrink.sizes.length ? (
                            <View style={styles.optionsRow}>
                                {pressedDrink.sizes.map(size => (
                                    <Pressable
                                        key={size.id}
                                        onPress={() => setSelectedSizeId(size.id)}
                                        accessibilityRole="button"
                                        accessibilityLabel={`${size.sizeName} size`}
                                        style={[
                                            styles.option,
                                            selectedSize?.id === size.id &&
                                                styles.optionActive,
                                        ]}
                                    >
                                        <Text
                                            style={[
                                                styles.optionText,
                                                selectedSize?.id === size.id &&
                                                    styles.optionTextActive,
                                            ]}
                                        >
                                         {formatSizeLabel(size.sizeName, size.ounces)}  
                                        </Text>
                                    </Pressable>
                                ))}
                            </View>
                        ) : (
                            <View style={styles.missingOption}>
                                <Text style={styles.missingOptionText}>
                                    Size information not provided.
                                </Text>
                            </View>
                        )}

                        <Text style={styles.nutritionTitle}>Milk</Text>
                        {pressedDrink.milkTypes?.length ? (
                            <View style={styles.optionsRow}>
                                {pressedDrink.milkTypes.map(milk => (
                                    <Pressable
                                        key={milk}
                                        onPress={() => setSelectedMilk(milk)}
                                        accessibilityRole="button"
                                        accessibilityLabel={`${milk} milk option`}
                                        style={[
                                            styles.option,
                                            selectedMilk === milk &&
                                                styles.optionActive,
                                        ]}
                                    >
                                        <Text
                                            style={[
                                                styles.optionText,
                                                selectedMilk === milk &&
                                                    styles.optionTextActive,
                                            ]}
                                        >
                                            {milk}
                                        </Text>
                                    </Pressable>
                                ))}
                            </View>
                        ) : (
                            <Text style={styles.ingredientsList}>
                                Milk options not provided.
                            </Text>
                        )}

                        <Text style={styles.nutritionTitle}>Syrup choices</Text>
                        {pressedDrink.syrupTypes?.length ? (
                            <View style={styles.optionsRow}>
                                {pressedDrink.syrupTypes.map(syrup => (
                                    <View key={syrup} style={styles.option}>
                                        <Text style={styles.optionText}>{syrup}</Text>
                                    </View>
                                ))}
                            </View>
                        ) : (
                            <Text style={styles.ingredientsList}>
                                Syrup choices not provided.
                            </Text>
                        )}

                        <Text style={styles.nutritionTitle}>
                            Nutrition
                        </Text>
                        <View style={styles.nutritionBox}>
                            <View
                                style={[
                                    styles.nutritionCell,
                                    styles.firstNutritionCell
                                ]}
                            >
                                <Text style={styles.nutritionLabel}>
                                    Calories
                                </Text>
                                <Text
                                    style={[
                                        styles.nutritionText,
                                        (nutrition?.calories == null || !Number.isFinite(nutrition.calories) || nutrition.calories < 0) &&
                                            styles.nutritionMissingText
                                    ]}
                                >
                                    {formatNutrition(nutrition?.calories, "cal")}
                                </Text>
                            </View>

                            <View style={styles.nutritionCell}>
                                <Text style={styles.nutritionLabel}>
                                    Sugar
                                </Text>
                                <Text
                                    style={[
                                        styles.nutritionText,
                                        (nutrition?.sugar == null || !Number.isFinite(nutrition.sugar) || nutrition.sugar < 0) &&
                                            styles.nutritionMissingText
                                    ]}
                                >
                                    {formatNutrition(nutrition?.sugar, "g")}
                                </Text>
                            </View>

                            <View
                                style={[
                                    styles.nutritionCell,
                                    styles.lastNutritionCell
                                ]}
                            >
                                <Text style={styles.nutritionLabel}>
                                    Caffeine
                                </Text>
                                <Text
                                    style={[
                                        styles.nutritionText,
                                        (nutrition?.caffeine == null || !Number.isFinite(nutrition.caffeine) || nutrition.caffeine < 0) &&
                                            styles.nutritionMissingText
                                    ]}
                                >
                                    {formatNutrition(nutrition?.caffeine, "mg")}
                                </Text>
                            </View>
                        </View>

                        <Pressable
                            onPress={() => setShowNutrition(!showNutrition)}
                            accessibilityRole="button"
                            style={styles.nutritionMore}
                        >
                            <Text style={styles.nutritionMoreText}>
                                Full nutrition facts
                            </Text>
                            <Ionicons
                                name={showNutrition ? "remove" : "add"}
                                size={23}
                                color={theme.icon}
                            />
                        </Pressable>

                        {showNutrition && (
                            <Text style={styles.nutritionNote}>
                                {nutrition
                                    ? [
                                        nutrition.totalFatG != null
                                            ? `Total fat: ${nutrition.totalFatG} g`
                                            : null,
                                        nutrition.cholesterolMg != null
                                            ? `Cholesterol: ${nutrition.cholesterolMg} mg`
                                            : null,
                                        nutrition.sodiumMg != null
                                            ? `Sodium: ${nutrition.sodiumMg} mg`
                                            : null,
                                        nutrition.carbsG != null
                                            ? `Carbs: ${nutrition.carbsG} g`
                                            : null,
                                        nutrition.proteinG != null
                                            ? `Protein: ${nutrition.proteinG} g`
                                            : null,
                                    ].filter(Boolean).join(" · ") ||
                                        "Additional nutrition facts not provided."
                                    : "Additional nutrition facts not provided."}
                            </Text>
                        )}

                        {selectedMilk && (
                            <Text style={styles.nutritionNote}>
                                Nutrition values are not adjusted for your milk
                                choice. Confirm with the café.
                            </Text>
                        )}

                        <Text style={styles.allergensTitle}>Allergens</Text>
                        {pressedDrink.allergens?.length ? (
                            <View style={styles.contains}>
                                <View style={styles.containsDot} />
                                <Text style={styles.containsText}>
                                    <Text style={styles.containsNames}>
                                        {pressedDrink.allergens
                                            .map(name => name.charAt(0).toUpperCase() + name.slice(1))
                                            .join(", ")}
                                    </Text>
                                    <Text style={styles.containsNote}>
                                        {" "}· confirm with the café before ordering
                                    </Text>
                                </Text>
                            </View>
                        ) : pressedDrink.allergensKnown ? (
                            <View style={styles.allergenMissing}>
                                <Text style={styles.allergenMissingText}>
                                    Source lists no allergens for the default recipe.
                                </Text>
                                <Text style={styles.allergenMissingText}>
                                    Confirm ingredients and cross-contact with the café before ordering.
                                </Text>
                            </View>
                        ) : (
                            <View style={styles.allergenMissing}>
                                <Text style={styles.allergenMissingText}>
                                    Allergen information not provided.
                                </Text>
                                <Text style={styles.allergenMissingText}>
                                    Confirm ingredients and cross-contact
                                    with the café before ordering.
                                </Text>
                            </View>
                        )}
                        {pressedDrink.allergensKnown && (
                            <Text style={styles.allergenMissingText}>
                                Milk or syrup choices may change ingredients and allergens. Confirm with the café.
                            </Text>
                        )}

                        <Text style={styles.recipeTitle}>Ingredients</Text>
                        <Text style={styles.ingredientsList}>
                            Ingredients not provided.
                        </Text>

                        <ReviewsSection
                            key={drinkId}
                            reviews={reviews}
                            loading={reviewsLoading}
                            error={reviewsError}
                            onRetry={() => setReviewRetry(value => value + 1)}
                            signedIn={status === "signedIn"}
                            saving={savingReview}
                            onSubmit={addReview}
                        />

                        <View style={styles.buttonContainer}>
                            <Pressable
                                style={styles.getDirButton}
                                disabled={!hasCoordinates}
                                onPress={() => { void openDirections(location); }}
                            >
                                <Text style={styles.getDirButtonText}>
                                    Get Directions
                                </Text>
                            </Pressable>
                            <Pressable
                                style={styles.viewStoreButton}
                                disabled={!location}
                                onPress={() =>
                                    navigation.navigate("CafeDetails", {
                                        locationId: location?.id
                                    })
                                }
                            >
                                <Text style={styles.viewStoreText}>
                                    View Store
                                </Text>
                            </Pressable>
                        </View>
                    </View>
                )}
            </ScrollView>
        </SafeAreaView>
    );
}

const makeStyles = (theme: Theme) =>
    StyleSheet.create({
        safeArea: {
            flex: 1,
            backgroundColor: theme.background
        },
        scrollContainer: {
            paddingHorizontal: 20,
            paddingBottom: 40
        },
        fullHeight: { flexGrow: 1 },
        stateArea: {
            flex: 1,
            minHeight: 350,
            alignItems: "center",
            justifyContent: "center",
            paddingHorizontal: 20,
        },
        stateIcon: {
            width: 82,
            height: 82,
            borderRadius: 27,
            backgroundColor: theme.chip,
            alignItems: "center",
            justifyContent: "center",
            marginBottom: 18,
        },
        stateTitle: {
            color: theme.text,
            fontSize: 22,
            fontWeight: "700",
            textAlign: "center",
            marginTop: 16,
            marginBottom: 10,
        },
        stateMessage: {
            color: theme.subtext,
            fontSize: 15,
            lineHeight: 22,
            textAlign: "center",
            marginBottom: 22,
        },
        retryButton: {
            backgroundColor: theme.button,
            paddingHorizontal: 26,
            paddingVertical: 13,
            borderRadius: 14,
        },
        retryButtonText: { color: theme.buttonText, fontSize: 16, fontWeight: "700" },
        backButton: {
            width: 36,
            height: 36,
            borderRadius: 18,
            alignItems: "center",
            justifyContent: "center",
            backgroundColor: theme.chip,
            marginTop: 8,
            marginBottom: 12
        },
        card: { paddingVertical: 12 },
        imagePlaceholder: {
            width: "100%",
            aspectRatio: 1,
            borderRadius: 8,
            backgroundColor: theme.band,
            marginBottom: 16,
            alignItems: "center",
            justifyContent: "center",
        },
        titleRow: {
            flexDirection: "row",
            justifyContent: "space-between",
            alignItems: "center",
            width: "100%"
        },
        likeButton: {
            width: 40,
            height: 40,
            borderRadius: 20,
            backgroundColor: theme.chip,
            alignItems: "center",
            justifyContent: "center"
        },
        titleText: {
            fontSize: 24,
            fontWeight: "bold",
            color: theme.text,
            flex: 1,
            marginRight: 12
        },
        locationText: {
            fontSize: 14,
            color: theme.subtext,
            flexShrink: 1
        },
        metaRow: {
            flexDirection: "row",
            justifyContent: "space-between",
            alignItems: "center",
            gap: 8
        },
        price: {
            fontWeight: "700",
            color: theme.text
        },
        nutritionTitle: {
            fontSize: 17,
            fontWeight: "bold",
            color: theme.text,
            marginTop: 30,
            marginBottom: 11
        },
        nutritionBox: {
            flexDirection: "row",
            alignItems: "center",
            paddingVertical: 16,
            borderTopWidth: StyleSheet.hairlineWidth,
            borderBottomWidth: StyleSheet.hairlineWidth,
            borderColor: theme.divider
        },
        nutritionCell: {
            flex: 1,
            minWidth: 0,
            paddingHorizontal: 8,
            borderRightWidth: StyleSheet.hairlineWidth,
            borderRightColor: theme.divider
        },
        firstNutritionCell: { paddingLeft: 0 },
        lastNutritionCell: {
            paddingRight: 0,
            borderRightWidth: 0
        },
        nutritionLabel: {
            fontSize: 13,
            color: theme.subtext,
            marginBottom: 6
        },
        nutritionMore: {
            flexDirection: "row",
            justifyContent: "space-between",
            alignItems: "center",
            minHeight: 50,
            paddingVertical: 12
        },
        nutritionMoreText: {
            fontSize: 16,
            fontWeight: "600",
            color: theme.icon
        },
        nutritionText: {
            fontSize: 20,
            fontWeight: "700",
            color: theme.text
        },
        nutritionMissingText: {
            fontSize: 12,
            fontWeight: "600"
        },
        nutritionNote: {
            fontSize: 12,
            color: theme.subtext,
            lineHeight: 18
        },
        allergensTitle: {
            fontSize: 17,
            fontWeight: "bold",
            color: theme.text,
            marginTop: 30,
            marginBottom: 11
        },
        recipeTitle: {
            fontSize: 17,
            fontWeight: "bold",
            color: theme.text,
            marginTop: 30,
            marginBottom: 11
        },
        ingredientsList: {
            fontSize: 14,
            color: theme.subtext,
            lineHeight: 21,
            marginBottom: 8
        },
        missingOption: {
            backgroundColor: theme.chip,
            borderRadius: 14,
            padding: 12,
            alignSelf: "flex-start"
        },
        missingOptionText: {
            color: theme.subtext,
            fontSize: 14
        },
        optionsRow: {
            flexDirection: "row",
            flexWrap: "wrap",
            gap: 8
        },
        option: {
            backgroundColor: theme.chip,
            borderRadius: 18,
            paddingVertical: 9,
            paddingHorizontal: 16
        },
        optionActive: {
            backgroundColor: theme.chipActive
        },
        optionText: {
            color: theme.chipText,
            fontSize: 14,
            fontWeight: "600"
        },
        optionTextActive: {
            color: theme.chipActiveText
        },
        allergenMissing: {
            backgroundColor: theme.band,
            borderRadius: 14,
            padding: 14,
            gap: 5
        },
        allergenMissingText: {
            color: theme.subtext,
            fontSize: 13,
            lineHeight: 19
        },
        ratingLine: {
            flexDirection: "row",
            alignItems: "center",
            gap: 6,
            marginTop: 12
        },
        ratingLineStar: {
            fontSize: 15,
            color: "#C58B16"
        },
        ratingLineStarOff: {
            color: theme.subtext,
            opacity: 0.35
        },
        ratingLineValue: {
            fontSize: 14,
            fontWeight: "700",
            color: theme.text
        },
        ratingLineText: {
            fontSize: 14,
            color: theme.subtext
        },
        contains: {
            flexDirection: "row",
            alignItems: "center",
            gap: 8
        },
        containsDot: {
            width: 8,
            height: 8,
            borderRadius: 4,
            backgroundColor: "#B45309"
        },
        containsText: {
            flex: 1,
            fontSize: 14,
            lineHeight: 20
        },
        containsNames: {
            fontWeight: "700",
            color: theme.text
        },
        containsNote: {
            color: theme.subtext
        },
        buttonContainer: {
            marginTop: 26,
            gap: 10
        },
        getDirButtonText: {
            fontSize: 16,
            fontWeight: "bold",
            color: theme.buttonText
        },
        viewStoreText: {
            fontSize: 16,
            fontWeight: "bold",
            color: theme.text
        },
        getDirButton: {
            paddingVertical: 14,
            borderRadius: 28,
            backgroundColor: theme.button,
            alignItems: "center",
            justifyContent: "center",
            marginVertical: 0
        },
        viewStoreButton: {
            paddingVertical: 14,
            borderRadius: 28,
            alignItems: "center",
            justifyContent: "center",
            borderWidth: 1,
            borderColor: theme.inputBorder,
            marginVertical: 0
        }
    });

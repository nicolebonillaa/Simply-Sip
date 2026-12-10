import React, { useEffect, useMemo, useState } from "react";
import {
    ActivityIndicator,
    Alert,
    Linking,
    Platform,
    Pressable,
    ScrollView,
    StyleSheet,
    Text,
    View,
} from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { useNavigation, useRoute, type RouteProp } from "@react-navigation/native";
import { SafeAreaView } from "react-native-safe-area-context";
import { isAxiosError } from "axios";
import { useAuth } from "../auth/AuthContext";
import { useFavorites } from "../favorites/FavoritesContext";

import MapPreview from "../components/MapPreview";
import { openDirections } from "../utils/directions";
import CafeDrinkImage from "../components/CafeDrinkImage";
import { distanceInMiles } from "../data/mapData";
import { useDeviceLocation } from "../location/DeviceLocationContext";
import type { MapSpot } from "../data/mapData";
import { getDrinks } from "../services/drinks";
import { getLocationById } from "../services/locations";
import { useTheme, type Theme } from "../theme/ThemeProvider";
import type { Drink, Location } from "../types";

type CafeRoute = RouteProp<{ CafeDetails: { locationId: number } }, "CafeDetails">;

export default function CafeDetails() {
    const navigation = useNavigation<any>();
    const route = useRoute<CafeRoute>();
    const { theme } = useTheme();
    const { coords } = useDeviceLocation();
    const styles = useMemo(() => makeStyles(theme), [theme]);
    const locationId = route.params?.locationId;
    const { status, token } = useAuth();
    const { cafes: favoriteCafes, loading: favoritesLoading, error: favoritesError, pendingCafeIds, toggleCafe } = useFavorites();
    const isSaved = favoriteCafes.some(item => item.locationId === locationId);

    async function onFavoritePress() {
        if (status !== "signedIn" || !token) {
            Alert.alert("Log in to save cafés", "Sign in from Profile to keep your favorites.");
            return;
        }
        if (favoritesLoading) return;
        if (favoritesError) {
            Alert.alert("Favorites unavailable", "Open Favorites and try loading them again.");
            return;
        }
        try { await toggleCafe(locationId); }
        catch { Alert.alert("Unable to update favorite", "Please try again."); }
    }

    const [cafe, setCafe] = useState<Location | null>(null);
    const [drinks, setDrinks] = useState<Drink[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<"not-found" | "network" | null>(null);
    const [retry, setRetry] = useState(0);

    useEffect(() => {
        let active = true;
        async function load() {
            setLoading(true);
            setError(null);
            setCafe(null);
            setDrinks([]);
            if (typeof locationId !== "number" || !Number.isInteger(locationId) || locationId <= 0) {
                setError("not-found");
                setLoading(false);
                return;
            }
            try {
                const [location, items] = await Promise.all([
                    getLocationById(locationId),
                    getDrinks({ locationId }),
                ]);
                if (active) {
                    setCafe(location);
                    setDrinks(items);
                }
            } catch (cause) {
                if (active) {
                    setError(isAxiosError(cause) && cause.response?.status === 404 ? "not-found" : "network");
                }
            } finally {
                if (active) setLoading(false);
            }
        }
        void load();
        return () => { active = false; };
    }, [locationId, retry]);

    const groups = useMemo(() => {
        const byCategory = new Map<string, Drink[]>();
        for (const drink of drinks) {
            const name = drink.category || "Other";
            const list = byCategory.get(name) ?? [];
            list.push(drink);
            byCategory.set(name, list);
        }
        return Array.from(byCategory.entries()).sort(([a], [b]) => a.localeCompare(b));
    }, [drinks]);

    const hasCoordinates = cafe &&
        Number.isFinite(cafe.latitude) && Number.isFinite(cafe.longitude);
    const mapSpot: MapSpot | null = hasCoordinates && cafe ? {
        id: cafe.id,
        name: cafe.name,
        address: cafe.address,
        latitude: cafe.latitude,
        longitude: cafe.longitude,
    } : null;
    const miles = mapSpot && coords ? distanceInMiles(coords, mapSpot) : null;

    return (
        <SafeAreaView style={styles.screen}>
            <ScrollView contentContainerStyle={[styles.content, (loading || !!error) && styles.fullHeight]}>
                <Pressable onPress={() => navigation.goBack()} style={styles.back}
                    accessibilityRole="button" accessibilityLabel="Back">
                    <Ionicons name="arrow-back" size={22} color={theme.text} />
                </Pressable>

                {loading ? (
                    <View style={styles.stateArea}>
                        <ActivityIndicator size="large" color={theme.icon} accessibilityLabel="Loading café details" />
                        <Text style={styles.stateTitle}>Loading café details</Text>
                        <Text style={styles.stateMessage}>Getting the café and its drinks…</Text>
                    </View>
                ) : error ? (
                    <View style={styles.stateArea}>
                        <View style={styles.stateIcon}>
                            <Ionicons
                                name={error === "not-found" ? "cafe-outline" : "cloud-offline-outline"}
                                size={38}
                                color={theme.icon}
                            />
                        </View>
                        <Text style={styles.stateTitle} accessibilityRole="alert">
                            {error === "not-found" ? "Café not found" : "Café details unavailable"}
                        </Text>
                        <Text style={styles.stateMessage}>
                            {error === "not-found"
                                ? "This café isn’t available in Simply Sip."
                                : "We couldn’t load this café right now. Please try again."}
                        </Text>
                        {error === "network" && (
                            <Pressable
                                style={styles.retryButton}
                                onPress={() => setRetry((value) => value + 1)}
                                accessibilityRole="button"
                                accessibilityLabel="Try loading café details again"
                            >
                                <Text style={styles.retryText}>Try again</Text>
                            </Pressable>
                        )}
                    </View>                ) : cafe ? (
                    <>
                        <CafeDrinkImage uri={cafe.imageUrl} style={styles.photo} label={`${cafe.name} café photo`} />
                        <View style={styles.titleRow}>
                            <Text style={styles.title}>{cafe.name}</Text>
                            <Pressable onPress={() => { void onFavoritePress(); }}
                                disabled={pendingCafeIds.includes(locationId) || (status === "signedIn" && favoritesLoading)}
                                style={styles.saveButton} accessibilityRole="button"
                                accessibilityLabel={isSaved ? "Remove café from favorites" : "Save café to favorites"}>
                                <Ionicons name={isSaved ? "heart" : "heart-outline"} size={24} color={theme.icon} />
                            </Pressable>
                        </View>
                        <Text style={styles.address}>{cafe.address || "Address not available"}</Text>
                        {miles !== null && (
                            <Text style={styles.distance}>{miles.toFixed(1)} mi away</Text>
                        )}

                        <View style={styles.section}>
                            <Text style={styles.heading}>Location</Text>
                            {mapSpot ? (
                                <MapPreview
                                    key={cafe.id}
                                    spots={[mapSpot]}
                                    onPress={() => navigation.navigate("CafeMap", {
                                        spots: [mapSpot],
                                        focusOnSpot: true,
                                    })}
                                />
                            ) : (
                                <Text style={styles.address}>Map unavailable for this café.</Text>
                            )}
                        </View>

                        <View style={styles.section}>
                            <View style={styles.headingRow}>
                                <Text style={styles.heading}>Drinks at this café</Text>
                                <Text style={styles.count}>{drinks.length} {drinks.length === 1 ? "drink" : "drinks"}</Text>
                            </View>
                            {groups.length === 0 ? (
                                <View style={styles.menuEmpty}>
                                    <Ionicons name="cafe-outline" size={32} color={theme.icon} />
                                    <Text style={styles.menuEmptyTitle}>No drinks listed yet</Text>
                                    <Text style={styles.menuEmptyMessage}>
                                        This café doesn’t have a menu in Simply Sip yet.
                                    </Text>
                                </View>
                            ) : groups.map(([category, items]) => (
                                <View key={category} style={styles.group}>
                                    <Text style={styles.groupTitle}>{category}</Text>
                                    {items.map((item) => (
                                        <Pressable key={item.id} style={styles.drink}
                                            onPress={() => navigation.navigate("DrinkDetails", { drinkId: item.id })}
                                            accessibilityRole="button"
                                            accessibilityLabel={`View ${item.name} details`}>
                                            <CafeDrinkImage
                                                uri={item.imageUrl}
                                                style={styles.drinkPhoto}
                                                label={`${item.name} photo`}
                                                iconSize={24}
                                            />
                                            <View style={styles.drinkInfo}>
                                                <Text style={styles.drinkName}>{item.name}</Text>
                                                {item.price != null && (
                                                    <Text style={styles.price}>${item.price.toFixed(2)}</Text>
                                                )}
                                            </View>
                                            <Ionicons name="chevron-forward" size={20} color={theme.icon} />
                                        </Pressable>
                                    ))}
                                </View>
                            ))}
                        </View>

                        {mapSpot && (
                            <Pressable style={styles.directions} onPress={() => { void openDirections(cafe); }}>
                                <Text style={styles.directionsText}>Get Directions</Text>
                            </Pressable>
                        )}
                    </>
                ) : null}
            </ScrollView>
        </SafeAreaView>
    );
}

const makeStyles = (t: Theme) => StyleSheet.create({
    screen: { flex: 1, backgroundColor: t.background },
    content: { padding: 20, paddingBottom: 36 },
    fullHeight: { flexGrow: 1 },
    back: {
        width: 36, height: 36, borderRadius: 18, backgroundColor: t.chip,
        alignItems: "center", justifyContent: "center", marginBottom: 12
    },
    photo: { width: "100%", aspectRatio: 1, backgroundColor: t.band, borderRadius: 8 },
    title: { color: t.text, fontSize: 24, fontWeight: "700", marginTop: 16 },
    titleRow: { flexDirection: "row", alignItems: "center", justifyContent: "space-between", gap: 12 },
    saveButton: { backgroundColor: t.chip, borderRadius: 24, padding: 10, marginTop: 16 },
    address: { color: t.subtext, fontSize: 14, lineHeight: 21, marginTop: 5 },
    distance: {
        alignSelf: "flex-start", color: t.chipText, backgroundColor: t.chip,
        borderRadius: 20, paddingVertical: 9, paddingHorizontal: 14, fontWeight: "600", marginTop: 12
    },
    section: { marginTop: 22 },
    headingRow: { flexDirection: "row", alignItems: "baseline", justifyContent: "space-between" },
    heading: { color: t.text, fontSize: 16, fontWeight: "700", marginBottom: 10 },
    count: { color: t.subtext, fontSize: 12 },
    group: { marginTop: 14, gap: 9 },
    groupTitle: {
        color: t.subtext, fontSize: 13, fontWeight: "700", paddingBottom: 6,
        borderBottomWidth: StyleSheet.hairlineWidth, borderBottomColor: t.divider
    },
    drink: {
        flexDirection: "row", alignItems: "center", gap: 12, backgroundColor: t.band,
        borderRadius: 14, padding: 10
    },
    drinkPhoto: { width: 58, height: 58, borderRadius: 8, backgroundColor: t.chip },
    drinkInfo: { flex: 1 },
    drinkName: { color: t.text, fontSize: 15, fontWeight: "600" },
    price: { color: t.subtext, fontSize: 12, marginTop: 4 },
    directions: {
        backgroundColor: t.button, borderRadius: 26, padding: 15,
        alignItems: "center", marginTop: 25
    },
    directionsText: { color: t.buttonText, fontSize: 16, fontWeight: "700" },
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
        backgroundColor: t.chip,
        alignItems: "center",
        justifyContent: "center",
        marginBottom: 18,
    },
    stateTitle: {
        color: t.text,
        fontSize: 22,
        fontWeight: "700",
        textAlign: "center",
        marginTop: 16,
        marginBottom: 10,
    },
    stateMessage: {
        color: t.subtext,
        fontSize: 15,
        lineHeight: 22,
        textAlign: "center",
        marginBottom: 22,
    },
    retryButton: {
        backgroundColor: t.button,
        paddingHorizontal: 26,
        paddingVertical: 13,
        borderRadius: 14,
    },
    retryText: { color: t.buttonText, fontSize: 16, fontWeight: "700" },
    menuEmpty: {
        minHeight: 185,
        alignItems: "center",
        justifyContent: "center",
        paddingHorizontal: 20,
    },
    menuEmptyTitle: {
        color: t.text,
        fontSize: 19,
        fontWeight: "700",
        textAlign: "center",
        marginTop: 14,
        marginBottom: 8,
    },
    menuEmptyMessage: {
        color: t.subtext,
        fontSize: 14,
        lineHeight: 21,
        textAlign: "center",
    },
});

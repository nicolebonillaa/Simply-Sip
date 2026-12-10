import React, { useEffect, useMemo, useState } from "react";
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Linking,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import {
  useNavigation,
  useRoute,
} from "@react-navigation/native";
import { Ionicons } from "@expo/vector-icons";

import MapPreview from "../components/MapPreview";
import CafeDrinkImage from "../components/CafeDrinkImage";
import FilterModal from "./FilterModal";
import { CSUN, distanceInMiles } from "../data/mapData";
import { useDeviceLocation } from "../location/DeviceLocationContext";
import type { MapSpot } from "../data/mapData";
import { useTheme } from "../theme/ThemeProvider";
import type { Theme } from "../theme/ThemeProvider";
import type { Drink, Filters } from "../types";
import { getDrinks } from "../services/drinks";
import { useAuth } from "../auth/AuthContext";
import { useFavorites } from "../favorites/FavoritesContext";
import {
  DEFAULT_FILTERS,
  applyFilters,
  countActiveFilters,
  describeFilters,
  selectDisplaySize,
  supportedFilters,
  toDrinkParams,
} from "../utils/filters";

export default function SearchResults() {
  const route = useRoute<any>();

  return (
    <SearchResultsContent
      key={JSON.stringify(route.params ?? {})}
      initialQuery={route.params?.query ?? ""}
      initialFilters={supportedFilters(
        route.params?.filters ?? DEFAULT_FILTERS,
      )}
    />
  );
}

function SearchResultsContent({
  initialQuery,
  initialFilters,
}: {
  initialQuery: string;
  initialFilters: Filters;
}) {
  const navigation = useNavigation<any>();
  const { theme } = useTheme();
  const styles = useMemo(() => makeStyles(theme), [theme]);
  const { status, token } = useAuth();
  const { drinks: favoriteDrinks, loading: favoritesLoading, error: favoritesError, pendingDrinkIds, toggleDrink } = useFavorites();

  const [query, setQuery] = useState(initialQuery);
  const [filters, setFilters] =
    useState<Filters>(initialFilters);

  const [request, setRequest] = useState(() => ({
    query: initialQuery,
    filters: initialFilters,
  }));

  const [drinks, setDrinks] = useState<Drink[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retry, setRetry] = useState(0);
  const [filterVisible, setFilterVisible] = useState(false);
  const { coords, status: locationStatus, canAskAgain, refresh: refreshLocation } = useDeviceLocation();
  const origin = coords ?? CSUN; // Campus is used only to bound the catalogue when location is off.
  const distanceAvailable = coords !== null && locationStatus === "granted";
  const effectiveFilters = useMemo(() => distanceAvailable ? request.filters : {
    ...request.filters,
    maxDistance: null,
    sort: request.filters.sort.filter((sort) => sort !== "distance"),
  }, [request.filters, distanceAvailable]);

  useEffect(() => {
    let active = true;

    async function loadResults() {
      if (locationStatus === "checking") return;
      setLoading(true);
      setError(null);
      setDrinks([]);

      try {
        const items = await getDrinks(
          toDrinkParams(request.query, effectiveFilters, origin),
        );

        if (active) setDrinks(items);
      } catch {
        if (active) {
          setError(
            "Unable to load search results. Please try again.",
          );
        }
      } finally {
        if (active) setLoading(false);
      }
    }

    void loadResults();

    return () => {
      active = false;
    };
  }, [request, retry, coords, locationStatus, effectiveFilters]);

  useEffect(() => {
    const next = query.trim();
    if (next === request.query.trim()) return;

    const timer = setTimeout(() => {
      setRequest((current) => ({ ...current, query: next }));
    }, 400);

    return () => clearTimeout(timer);
  }, [query, request.query]);

  const results = useMemo(
  () => applyFilters(drinks.filter((drink) => drink.location &&
    distanceInMiles(CSUN, drink.location) <= 2), effectiveFilters, origin),
  [drinks, effectiveFilters, coords],
);

  const mapSpots = useMemo(() => {
    const locations = new Map<number, MapSpot>();

    for (const drink of results) {
      if (drink.location) {
        const { id, name, address, latitude, longitude } =
          drink.location;

        locations.set(id, {
          id,
          name,
          address,
          latitude,
          longitude,
        });
      }
    }

    return Array.from(locations.values());
  }, [results]);

  const hasPending =
    query.trim() !== request.query.trim() ||
    JSON.stringify(filters) !==
    JSON.stringify(request.filters);

  const activeCount = countActiveFilters(distanceAvailable ? filters : {
    ...filters, maxDistance: null, sort: filters.sort.filter((sort) => sort !== "distance"),
  });
  const appliedTags = describeFilters(effectiveFilters);

  const runSearch = () => {
    setRequest({
      query: query.trim(),
      filters,
    });
  };

  const toggleSaved = async (id: number) => {
    if (status !== "signedIn" || !token) {
      Alert.alert("Log in to save drinks", "Sign in from Profile to keep your favorites.");
      return;
    }
    if (favoritesLoading) return;
    if (favoritesError) {
      Alert.alert("Favorites unavailable", "Open Favorites and try loading them again.");
      return;
    }
    try { await toggleDrink(id); }
    catch { Alert.alert("Unable to update favorite", "Please try again."); }
  };

  const header = (
    <View>
      <View style={styles.searchRow}>
        <View style={styles.searchBox}>
          <Pressable
            style={[
              styles.searchButton,
              hasPending && styles.searchButtonHot,
            ]}
            onPress={runSearch}
            accessibilityRole="button"
            accessibilityLabel="Search with filters"
          >
            <Ionicons
              name="search"
              size={18}
              color={
                hasPending
                  ? theme.buttonText
                  : theme.subtext
              }
            />
          </Pressable>

          <TextInput
            value={query}
            onChangeText={setQuery}
            onSubmitEditing={runSearch}
            placeholder="Search drinks"
            placeholderTextColor={theme.subtext}
            style={styles.searchInput}
            returnKeyType="search"
          />

          <Pressable
            style={styles.filterIconButton}
            onPress={() => setFilterVisible(true)}
            accessibilityLabel="Open filters"
          >
            <Ionicons
              name="options-outline"
              size={22}
              color={theme.icon}
            />

            {activeCount > 0 && (
              <View style={styles.badge}>
                <Text style={styles.badgeText}>
                  {activeCount}
                </Text>
              </View>
            )}
          </Pressable>
        </View>
      </View>

      <View style={styles.locationRow}>
        <Ionicons name="location-outline" size={16} color={theme.icon} />
        <Text style={styles.locationText}>
          {locationStatus === "checking" ? "Finding your location…" : distanceAvailable ? "Near you" : "Simply Sip area · Northridge"}
        </Text>
        <Text style={styles.radiusText}>
          {distanceAvailable ? `${request.filters.maxDistance ?? 2} mi area` : "Campus cafés"}
        </Text>
      </View>
      {!distanceAvailable && locationStatus !== "checking" && (
        <View style={styles.locationBanner}>
          <View style={styles.locationBannerCopy}>
            <Text style={styles.locationBannerTitle}>See what's near you</Text>
            <Text style={styles.locationBannerMessage}>Allow location to see distances and nearby results.</Text>
          </View>
          <Pressable onPress={() => { void (canAskAgain ? refreshLocation() : Linking.openSettings()); }} style={styles.locationBannerButton} accessibilityRole="button" accessibilityLabel={canAskAgain ? "Enable location" : "Open location settings"}>
            <Text style={styles.locationBannerButtonText}>{canAskAgain ? "Enable" : "Settings"}</Text>
          </Pressable>
        </View>
      )}

      {appliedTags.length > 0 && (
        <View style={styles.tagRow}>
          {appliedTags.map((tag) => (
            <View key={tag} style={styles.tag}>
              <Text style={styles.tagText}>{tag}</Text>
            </View>
          ))}
        </View>
      )}

      {!loading && !error && mapSpots.length > 0 && (
        <MapPreview
          style={styles.mapPreview}
          spots={mapSpots}
          onPress={() =>
            navigation.navigate("MapScreen", {
              spots: mapSpots,
            })
          }
        />
      )}

      <View style={styles.headingRow}>
        <Text style={styles.heading}>
          {distanceAvailable ? "Drinks near you" : "Explore drinks"}
        </Text>

        {!loading && !error && (
          <Text style={styles.count}>
            {results.length}{" "}
            {results.length === 1 ? "result" : "results"}
          </Text>
        )}
      </View>
    </View>
  );

  return (
    <SafeAreaView
      style={styles.container}
      edges={["top"]}
    >
      <FlatList
        data={loading || error ? [] : results}
        keyExtractor={(item) => String(item.id)}
        ListHeaderComponent={header}
        ListEmptyComponent={
          <View style={styles.stateArea}>
            {loading ? (
              <>
                <ActivityIndicator
                  color={theme.icon}
                  size="large"
                  accessibilityLabel="Loading search results"
                />
                <Text style={styles.stateTitle}>Searching for drinks</Text>
                <Text style={styles.stateMessage}>
                  Finding drinks in your area…
                </Text>
              </>
            ) : error ? (
              <>
                <View style={styles.stateIcon}>
                  <Ionicons
                    name="cloud-offline-outline"
                    size={38}
                    color={theme.icon}
                  />
                </View>
                <Text style={styles.stateTitle} accessibilityRole="alert">
                  Unable to load search results
                </Text>
                <Text style={styles.stateMessage}>
                  Check your internet connection and try again.
                </Text>
                <Pressable
                  style={styles.retryButton}
                  onPress={() => setRetry((value) => value + 1)}
                  accessibilityRole="button"
                >
                  <Text style={styles.retryText}>Try again</Text>
                </Pressable>
              </>
            ) : (
              <>
                <View style={styles.stateIcon}>
                  <Ionicons name="search-outline" size={38} color={theme.icon} />
                </View>
                <Text style={styles.stateTitle}>
                  {coords && distanceAvailable && distanceInMiles(CSUN, coords) > 2 ? "You're outside our area" : "No drinks found"}
                </Text>
                <Text style={styles.stateMessage}>
                  {coords && distanceAvailable && distanceInMiles(CSUN, coords) > 2
                    ? "Simply Sip currently features cafés around CSUN. Explore the map or check back when you're nearby."
                    : "Try a different search or remove a filter."}
                </Text>
                {coords && distanceAvailable && distanceInMiles(CSUN, coords) > 2 && (
                  <Pressable style={styles.retryButton} onPress={() => navigation.navigate("MapScreen")}
                    accessibilityRole="button" accessibilityLabel="Explore cafés around CSUN">
                    <Text style={styles.retryText}>Explore campus cafés</Text>
                  </Pressable>
                )}
                {(request.filters.maxCalories !== null || request.filters.maxSugar !== null || request.filters.allergens.length > 0) && (
                  <Text style={styles.stateMessage}>
                    Drinks without published nutrition or allergen information may be excluded by your filters.
                  </Text>
                )}
              </>
            )}
          </View>
        }
        contentContainerStyle={styles.listContent}
        keyboardShouldPersistTaps="handled"
        renderItem={({ item }) => {
          const isSaved = favoriteDrinks.some(favorite => favorite.drink?.id === item.id);
          const displayedSize = selectDisplaySize(item, request.filters);

          const nutrition = displayedSize?.nutritionFacts;

          const distance = coords && distanceAvailable && item.location
            ? distanceInMiles(coords, item.location)
            : null;

          const nutritionText = [
            nutrition?.calories != null
              ? `${nutrition.calories} cal`
              : null,
            nutrition?.sugar != null
              ? `${nutrition.sugar} g sugar`
              : null,
          ]
            .filter(Boolean)
            .join(" · ");

          return (
            <View style={styles.card}>
              <CafeDrinkImage
                uri={item.imageUrl}
                style={styles.photo}
                label={`${item.name} photo`}
                fallback={<Ionicons name="cafe-outline" size={34} color={theme.subtext} />}
              />

              <Pressable
                style={styles.cardText}
                onPress={() => navigation.navigate("DrinkDetails", { drinkId: item.id })}
                accessibilityRole="button"
                accessibilityLabel={`View ${item.name} details`}
              >
                <Text style={styles.name}>{item.name}</Text>
                <Text style={styles.meta}>
                  {item.location?.name ?? "Café unavailable"}
                </Text>
                <Text style={styles.meta}>
                  {distance !== null ? `${distance.toFixed(1)} mi away · ` : ""}
                  {displayedSize?.price != null ? `$${displayedSize.price.toFixed(2)}` : item.category}
                </Text>
                <Text style={styles.meta}>
                  {[
                    displayedSize?.sizeName,
                    nutritionText,
                  ].filter(Boolean).join(" · ") || item.category}
                </Text>
              </Pressable>
              <Pressable
                style={styles.saveButton}
                onPress={() => { void toggleSaved(item.id); }}
                disabled={pendingDrinkIds.includes(item.id) || (status === "signedIn" && favoritesLoading)}
                accessibilityRole="button"
                accessibilityLabel={isSaved ? "Remove drink from favorites" : "Save drink to favorites"}
                accessibilityState={{ selected: isSaved }}
              >
                <Ionicons name={isSaved ? "bookmark" : "bookmark-outline"} size={21} color={theme.icon} />
              </Pressable>
            </View>
          );
        }}
      />

      {
        filterVisible && (
          <FilterModal
            visible={filterVisible}
            initialFilters={filters}
            distanceOriginName="your location"
            distanceAvailable={distanceAvailable}
            onClose={() => setFilterVisible(false)}
            onApply={(selectedFilters) => {
              const nextFilters =
                supportedFilters(selectedFilters);

              setFilters(nextFilters);
              setRequest({
                query: query.trim(),
                filters: nextFilters,
              });
              setFilterVisible(false);
            }}
          />
        )
      }
    </SafeAreaView >
  );
}

const makeStyles = (t: Theme) =>
  StyleSheet.create({
    container: {
      flex: 1,
      backgroundColor: t.background,
    },
    listContent: {
      paddingHorizontal: 16,
      paddingBottom: 120,
    },
    mapPreview: { height: 176, borderRadius: 18 },
    searchRow: {
      marginTop: 8,
    },
    searchBox: {
      flexDirection: "row",
      alignItems: "center",
      height: 46,
      paddingLeft: 4,
      paddingRight: 6,
      borderRadius: 23,
      backgroundColor: t.band,
    },
    searchButton: {
      width: 38,
      height: 38,
      borderRadius: 19,
      alignItems: "center",
      justifyContent: "center",
    },
    searchButtonHot: {
      backgroundColor: t.button,
    },
    searchInput: {
      flex: 1,
      fontSize: 15,
      color: t.text,
      marginHorizontal: 4,
    },
    filterIconButton: {
      width: 38,
      height: 38,
      alignItems: "center",
      justifyContent: "center",
    },
    badge: {
      position: "absolute",
      top: 2,
      right: 0,
      minWidth: 16,
      height: 16,
      paddingHorizontal: 4,
      borderRadius: 8,
      backgroundColor: t.button,
      alignItems: "center",
      justifyContent: "center",
    },
    badgeText: {
      color: t.buttonText,
      fontSize: 10,
      fontWeight: "700",
    },
    locationRow: {
      flexDirection: "row", alignItems: "center", gap: 7, marginTop: 16, marginHorizontal: 2,
      marginBottom: 14,
    },
    locationText: { color: t.text, fontSize: 13, fontWeight: "600", flex: 1 },
    radiusText: { color: t.subtext, fontSize: 12 },
    locationBanner: {
      flexDirection: "row", alignItems: "center", gap: 12,
      backgroundColor: t.band, borderRadius: 14, padding: 13, marginBottom: 14,
    },
    locationBannerCopy: { flex: 1 },
    locationBannerTitle: { color: t.text, fontSize: 13, fontWeight: "700" },
    locationBannerMessage: { color: t.subtext, fontSize: 12, marginTop: 3 },
    locationBannerButton: { backgroundColor: t.button, borderRadius: 10, paddingVertical: 9, paddingHorizontal: 12 },
    locationBannerButtonText: { color: t.buttonText, fontWeight: "700", fontSize: 12 },
    tagRow: {
      flexDirection: "row",
      flexWrap: "wrap",
      gap: 6,
      marginTop: 12,
    },
    tag: {
      paddingVertical: 5,
      paddingHorizontal: 10,
      borderRadius: 999,
      borderWidth: 1,
      borderColor: t.inputBorder,
    },
    tagText: {
      fontSize: 12,
      color: t.text,
    },
    headingRow: {
      flexDirection: "row",
      justifyContent: "space-between",
      alignItems: "baseline",
      marginTop: 18,
      marginBottom: 12,
    },
    heading: {
      fontSize: 20,
      fontWeight: "700",
      color: t.text,
    },
    count: {
      fontSize: 13,
      color: t.subtext,
    },
    card: {
      flexDirection: "row", alignItems: "center", gap: 14,
      paddingVertical: 16, borderTopWidth: 1, borderTopColor: t.divider,
    },
    photo: {
      width: 92,
      height: 96,
      borderRadius: 14,
      backgroundColor: t.band,
      alignItems: "center",
      justifyContent: "center",
      overflow: "hidden",
    },
    photoImage: {
      width: "100%",
      height: "100%",
    },
    saveButton: {
      width: 30,
      height: 42,
      alignSelf: "flex-start",
      alignItems: "center",
      justifyContent: "center",
    },
    cardText: { flex: 1 },
    name: {
      fontSize: 17,
      fontWeight: "600",
      marginBottom: 5,
      color: t.text,
    },
    metaRow: {
      flexDirection: "row",
      alignItems: "center",
      flexWrap: "wrap",
      gap: 4,
      marginTop: 3,
    },
    meta: {
      fontSize: 13,
      color: t.subtext,
    },
    stateArea: {
      minHeight: 340,
      alignItems: "center",
      justifyContent: "center",
      paddingHorizontal: 24,
      paddingVertical: 36,
    },
    stateIcon: {
      width: 82,
      height: 82,
      borderRadius: 27,
      backgroundColor: t.chip,
      alignItems: "center",
      justifyContent: "center",
      marginBottom: 20,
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
      minHeight: 46,
      paddingHorizontal: 26,
      borderRadius: 14,
      backgroundColor: t.button,
      alignItems: "center",
      justifyContent: "center",
    },
    retryText: {
      color: t.buttonText,
      fontSize: 16,
      fontWeight: "700",
    },
  });

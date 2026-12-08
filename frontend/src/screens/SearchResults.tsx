import React, { useEffect, useMemo, useState } from "react";
import {
  ActivityIndicator,
  Alert,
  FlatList,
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
import * as Location from "expo-location";

import MapPreview from "../components/MapPreview";
import CafeDrinkImage from "../components/CafeDrinkImage";
import FilterModal from "./FilterModal";
import { CSUN, distanceInMiles } from "../data/mapData";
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
  type LatLng,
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
  const [deviceCoords, setDeviceCoords] = useState<LatLng | null>(null);
  const [findingLocation, setFindingLocation] = useState(false);
  const origin = deviceCoords ?? CSUN;
  const originName = deviceCoords ? "your location" : "CSUN";

  const useMyLocation = async () => {
    if (deviceCoords) {
      setDeviceCoords(null);
      return;
    }
    setFindingLocation(true);
    try {
      const permission = await Location.requestForegroundPermissionsAsync();
      if (permission.status !== "granted") {
        Alert.alert("Location unavailable", "Search is still centered on CSUN. You can allow location in your device settings.");
        return;
      }
      const position = await Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced });
      setDeviceCoords({ latitude: position.coords.latitude, longitude: position.coords.longitude });
    } catch {
      Alert.alert("Location unavailable", "Could not get your position. Search is still centered on CSUN.");
    } finally {
      setFindingLocation(false);
    }
  };

  useEffect(() => {
    let active = true;

    async function loadResults() {
      setLoading(true);
      setError(null);
      setDrinks([]);

      try {
        const items = await getDrinks(
          toDrinkParams(request.query, request.filters, origin),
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
  }, [request, retry, deviceCoords]);

  useEffect(() => {
    const next = query.trim();
    if (next === request.query.trim()) return;

    const timer = setTimeout(() => {
      setRequest((current) => ({ ...current, query: next }));
    }, 400);

    return () => clearTimeout(timer);
  }, [query, request.query]);

  const results = useMemo(
  () => applyFilters(drinks, request.filters, origin),
  [drinks, request.filters, deviceCoords],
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

  const activeCount = countActiveFilters(filters);
  const appliedTags = describeFilters(request.filters);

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

      <View style={styles.chipRow}>
        <View style={[styles.chip, styles.chipActive]}>
          <Text
            style={[
              styles.chipText,
              styles.chipTextActive,
            ]}
          >
            Within {request.filters.maxDistance ?? 2} miles of {originName}
          </Text>
        </View>
        <Pressable
          style={styles.chip}
          onPress={() => { void useMyLocation(); }}
          disabled={findingLocation}
          accessibilityRole="button"
          accessibilityLabel={deviceCoords ? "Search near CSUN" : "Search near my location"}
        >
          <Text style={styles.chipText}>
            {findingLocation ? "Finding location…" : deviceCoords ? "Use CSUN" : "Use my location"}
          </Text>
        </Pressable>
      </View>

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
          Drinks near {originName}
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
                  Checking drinks near CSUN…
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
                <Text style={styles.stateTitle}>No drinks found</Text>
                <Text style={styles.stateMessage}>
                  Try a different search or remove a filter.
                </Text>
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

          const distance = item.location
            ? distanceInMiles(origin, item.location)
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
              >

                <Pressable
                  style={styles.saveButton}
                  onPress={() => { void toggleSaved(item.id); }}
                  disabled={pendingDrinkIds.includes(item.id) || (status === "signedIn" && favoritesLoading)}
                  accessibilityRole="button"
                  accessibilityLabel={
                    isSaved
                      ? "Remove drink from favorites"
                      : "Save drink to favorites"
                  }
                  accessibilityState={{
                    selected: isSaved,
                  }}
                >
                  <Ionicons
                    name={
                      isSaved
                        ? "bookmark"
                        : "bookmark-outline"
                    }
                    size={18}
                    color={theme.icon}
                  />
                </Pressable>
              </CafeDrinkImage>

              <Pressable
                onPress={() => navigation.navigate("DrinkDetails", { drinkId: item.id })}
                accessibilityRole="button"
                accessibilityLabel={`View ${item.name} details`}
              >
                <Text style={styles.name}>{item.name}</Text>
                <Text style={styles.meta}>
                  {item.location?.name ?? "Café unavailable"}
                </Text>
                <Text style={styles.meta}>
                  {[
                    item.category,
                    distance !== null
                      ? `${distance.toFixed(2)} mi from ${originName}`
                      : null,
                  ].filter(Boolean).join(" · ")}
                </Text>
                <Text style={styles.meta}>
                  {[
                    displayedSize?.sizeName,
                    displayedSize?.price != null ? `$${displayedSize.price.toFixed(2)}` : null,
                    nutritionText,
                  ].filter(Boolean).join(" · ") || "Size and nutrition information unavailable"}
                </Text>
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
            distanceOriginName={originName}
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
    chipRow: {
      flexDirection: "row",
      flexWrap: "wrap",
      gap: 8,
      marginTop: 12,
    },
    chip: {
      height: 34,
      paddingHorizontal: 14,
      borderRadius: 17,
      backgroundColor: t.chip,
      alignItems: "center",
      justifyContent: "center",
    },
    chipActive: {
      backgroundColor: t.chipActive,
    },
    chipText: {
      fontSize: 13,
      fontWeight: "500",
      color: t.chipText,
    },
    chipTextActive: {
      color: t.chipActiveText,
    },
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
      marginBottom: 20,
    },
    photo: {
      height: 150,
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
      position: "absolute",
      top: 10,
      right: 10,
      width: 36,
      height: 36,
      borderRadius: 18,
      backgroundColor: t.background,
      alignItems: "center",
      justifyContent: "center",
    },
    name: {
      fontSize: 17,
      fontWeight: "600",
      marginTop: 10,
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

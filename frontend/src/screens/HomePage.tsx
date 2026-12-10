import React, { useCallback, useMemo, useState } from "react";
import {
  ActivityIndicator,
  FlatList,
  Image,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import { useFocusEffect, useNavigation } from "@react-navigation/native";
import { Ionicons } from "@expo/vector-icons";
import { isAxiosError } from "axios";

import { useAuth } from "../auth/AuthContext";
import CafeDrinkImage from "../components/CafeDrinkImage";
import {
  getHomeRecommendations,
  type RecommendedCafe,
  type RecommendedDrink,
} from "../services/recommendations";
import FilterModal from "./FilterModal";
import type { Filters } from "../types";
import {
  DEFAULT_FILTERS,
  countActiveFilters,
} from "../utils/filters";
import { useTheme, type Theme } from "../theme/ThemeProvider";
import { useDeviceLocation } from "../location/DeviceLocationContext";

function homeLoadErrorMessage(cause: unknown): string {
  if (isAxiosError(cause)) {
    if (cause.code === "ECONNABORTED" || cause.code === "ETIMEDOUT") {
      return "The server took too long to respond. Try again.";
    }
    if (!cause.response) {
      return "Can't reach the Simply Sip server. Check your connection and try again.";
    }
    if (cause.response.status === 401 || cause.response.status === 403) {
      return "Your sign-in has expired. Sign in again and retry.";
    }
    if (cause.response.status >= 500) {
      return "The Simply Sip server is having trouble. Try again shortly.";
    }
  }
  return "Unable to load drinks and cafés. Please try again.";
}

function logHomeLoadError(cause: unknown): void {
  if (!__DEV__) return;
  // Do not log the Axios error itself: its request config can contain the auth token.
  if (isAxiosError(cause)) {
    console.warn("Home recommendations request failed", {
      code: cause.code,
      status: cause.response?.status,
      message: cause.message,
    });
  } else {
    console.warn("Home recommendations response failed", {
      message: cause instanceof Error ? cause.message : String(cause),
    });
  }
}

export default function HomePage() {
  const navigation = useNavigation<any>();
  const { theme } = useTheme();
  const { coords } = useDeviceLocation();
  const styles = useMemo(() => makeStyles(theme), [theme]);

  const { status, token, user } = useAuth();

  const [search, setSearch] = useState("");
  const [filterVisible, setFilterVisible] = useState(false);
  const [selectedFilters, setSelectedFilters] =
    useState<Filters>(DEFAULT_FILTERS);

  const [drinks, setDrinks] = useState<RecommendedDrink[]>([]);
  const [cafes, setCafes] = useState<RecommendedCafe[]>([]);
  const [personalized, setPersonalized] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retry, setRetry] = useState(0);

  // Reload on first visit, when returning to Home, after login/logout,
  // and when the user taps Try again.
  useFocusEffect(
    useCallback(() => {
      if (status === "loading") return;

      let active = true;

      async function loadHome() {
        setLoading(true);
        setError(null);

        try {
          const result = await getHomeRecommendations(
            status === "signedIn" ? token : null,
          );

          if (!active) return;

          setDrinks(result.drinks);
          setCafes(result.cafes);
          setPersonalized(result.personalized);
        } catch (cause) {
          if (!active) return;

          logHomeLoadError(cause);
          setDrinks([]);
          setCafes([]);
          setPersonalized(false);
          setError(homeLoadErrorMessage(cause));
        } finally {
          if (active) setLoading(false);
        }
      }

      void loadHome();

      return () => {
        active = false;
      };
    }, [status, token, retry]),
  );

  const activeCount = countActiveFilters(selectedFilters);

  const handleSearch = () => {
    navigation.navigate("SearchResults", {
      query: search,
      filters: selectedFilters,
    });
  };

  const firstName = user?.name?.trim().split(/\s+/)[0];
  const welcomeName =
    status === "signedIn" && firstName ? firstName : "Guest";

  return (
    <SafeAreaView style={styles.container}>
      <ScrollView showsVerticalScrollIndicator={false}>
        <View style={styles.welcomeRow}>
          <View style={styles.tinyLogoFrame}>
            <Image
              style={styles.tinyLogo}
              source={require("../../assets/simply sip logo/app-logo.png")}
              accessibilityLabel="Simply Sip iced drink logo"
            />
          </View>

          <Text style={styles.welcomeTitle}>
            Welcome, {welcomeName}!
          </Text>
        </View>

        <View style={styles.searchRow}>
          <View style={styles.searchBox}>
            <Pressable
              style={styles.searchButton}
              onPress={handleSearch}
              accessibilityLabel="Search"
            >
              <Ionicons
                name="search"
                size={18}
                color={theme.subtext}
              />
            </Pressable>

            <TextInput
              value={search}
              onChangeText={setSearch}
              onSubmitEditing={handleSearch}
              placeholder="Search drinks"
              placeholderTextColor={theme.subtext}
              style={styles.input}
              returnKeyType="search"
            />

            <Pressable
              style={styles.filterButton}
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

        {loading && (
          <ActivityIndicator
            color={theme.icon}
            accessibilityLabel="Loading drinks and cafés"
          />
        )}

        {error && (
          <View style={styles.stateArea}>
            <View style={styles.stateIcon}>
              <Ionicons
                name="cloud-offline-outline"
                size={38}
                color={theme.icon}
              />
            </View>
            <Text
              style={styles.stateTitle}
              accessibilityRole="alert"
            >
              Couldn't load Home
            </Text>
            <Text style={styles.stateMessage}>{error}</Text>

            <Pressable
              style={styles.retryButton}
              onPress={() => setRetry((value) => value + 1)}
              accessibilityRole="button"
              accessibilityLabel="Try loading Home again"
            >
              <Text style={styles.retryText}>Try again</Text>
            </Pressable>
          </View>
        )}

        {!error && (
          <>
            <Text style={styles.popDrinksTitle}>
              {personalized
                ? "Explore Drinks for You"
                : "Popular Drinks"}
            </Text>

            <FlatList
              data={drinks}
              ListEmptyComponent={
                !loading && !error ? (
                  <Text style={styles.place}>
                    No drinks available yet.
                  </Text>
                ) : null
              }
              renderItem={({ item }) => (
                <Pressable
                  style={styles.card}
                  onPress={() =>
                    navigation.navigate("DrinkDetails", {
                      drinkId: item.drink.id,
                    })
                  }
                  accessibilityRole="button"
                  accessibilityLabel={`View ${item.drink.name} details`}
                >
                  <CafeDrinkImage
                    uri={item.drink.imageUrl}
                    style={styles.imagePlaceholder}
                    label={`${item.drink.name} photo`}
                  />

                  <Text style={styles.name} numberOfLines={2} ellipsizeMode="tail">
                    {item.drink.name}
                  </Text>

                  <Text style={styles.place} numberOfLines={2} ellipsizeMode="tail">
                    {item.drink.location?.name ??
                      "Café unavailable"}
                  </Text>

                  {item.reasons.length > 0 && (
                    <Text style={styles.reason} numberOfLines={2} ellipsizeMode="tail">
                      {item.reasons[0]}
                    </Text>
                  )}
                </Pressable>
              )}
              keyExtractor={(item) => String(item.drink.id)}
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.carouselContainer}
            />

            <Text style={styles.popStoresTitle}>
              {personalized
                ? "Cafés for You"
                : "Popular Cafés"}
            </Text>

            <FlatList
              data={cafes}
              ListEmptyComponent={
                !loading && !error ? (
                  <Text style={styles.place}>
                    No cafés available yet.
                  </Text>
                ) : null
              }
              renderItem={({ item }) => (
                <Pressable
                  style={styles.card}
                  onPress={() =>
                    navigation.navigate("CafeDetails", {
                      locationId: item.id,
                    })
                  }
                  accessibilityRole="button"
                  accessibilityLabel={`View ${item.name} café details`}
                >
                  <CafeDrinkImage
                    uri={item.imageUrl}
                    style={styles.imagePlaceholder}
                    label={`${item.name} café photo`}
                  />

                  <Text style={styles.name} numberOfLines={2} ellipsizeMode="tail">
                    {item.name}
                  </Text>
                </Pressable>
              )}
              keyExtractor={(item) => `cafe-${item.id}`}
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.carouselContainer}
            />
          </>
        )}
      </ScrollView>

      {filterVisible && (
        <FilterModal
          visible={filterVisible}
          initialFilters={selectedFilters}
          distanceOriginName="your location"
          distanceAvailable={coords !== null}
          onClose={() => setFilterVisible(false)}
          onApply={(newFilters) => {
            setSelectedFilters(newFilters);
            setFilterVisible(false);
          }}
        />
      )}
    </SafeAreaView>
  );
}

const makeStyles = (theme: Theme) =>
  StyleSheet.create({
    container: {
      flex: 1,
      backgroundColor: theme.background,
      paddingHorizontal: 1,
    },
    welcomeRow: {
      flexDirection: "row",
      alignItems: "center",
      paddingHorizontal: 15,
      marginBottom: 10,
    },
    tinyLogoFrame: {
      width: 70,
      height: 70,
      overflow: "hidden",
    },
    tinyLogo: {
      position: "absolute",
      width: 160,
      height: 160,
      left: -45,
      top: -45,
    },
    welcomeTitle: {
      fontSize: 22,
      fontWeight: "bold",
      marginLeft: 15,
      marginBottom: 10,
      marginTop: 15,
      color: theme.text,
      alignSelf: "center",
    },
    searchRow: {
      marginTop: 8,
      marginHorizontal: 12,
      marginBottom: 15,
    },
    searchBox: {
      flexDirection: "row",
      alignItems: "center",
      height: 46,
      paddingLeft: 4,
      paddingRight: 6,
      borderRadius: 23,
      backgroundColor: theme.band,
    },
    searchButton: {
      width: 38,
      height: 38,
      borderRadius: 19,
      alignItems: "center",
      justifyContent: "center",
    },
    input: {
      flex: 1,
      fontSize: 15,
      color: theme.text,
      marginHorizontal: 4,
    },
    filterButton: {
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
      backgroundColor: theme.button,
      alignItems: "center",
      justifyContent: "center",
    },
    badgeText: {
      color: theme.buttonText,
      fontSize: 10,
      fontWeight: "700",
    },
    popDrinksTitle: {
      fontSize: 18,
      fontWeight: "bold",
      marginLeft: 15,
      marginBottom: 10,
      marginTop: 15,
      color: theme.text,
    },
    popStoresTitle: {
      fontSize: 18,
      fontWeight: "bold",
      marginLeft: 15,
      marginBottom: 10,
      marginTop: 15,
      color: theme.text,
    },
    card: {
      backgroundColor: theme.background,
      padding: 12,
      marginLeft: 15,
      borderRadius: 12,
      width: 150,
      alignSelf: "flex-start",
    },
    imagePlaceholder: {
      width: "100%",
      height: 100,
      backgroundColor: theme.band,
      borderRadius: 6,
      marginBottom: 8,
    },
    name: {
      fontSize: 16,
      fontWeight: "bold",
      color: theme.text,
    },
    place: {
      fontSize: 14,
      color: theme.subtext,
      marginBottom: 4,
    },
    reason: {
      fontSize: 12,
      color: theme.subtext,
      marginTop: 4,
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
      backgroundColor: theme.chip,
      alignItems: "center",
      justifyContent: "center",
      marginBottom: 20,
    },
    stateTitle: {
      color: theme.text,
      fontSize: 22,
      fontWeight: "700",
      textAlign: "center",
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
      minHeight: 46,
      paddingHorizontal: 26,
      borderRadius: 14,
      backgroundColor: theme.button,
      alignItems: "center",
      justifyContent: "center",
    },
    retryText: {
      color: theme.buttonText,
      fontSize: 16,
      fontWeight: "700",
    },
    carouselContainer: {
      paddingRight: 15,
      paddingBottom: 15,
    },
  });

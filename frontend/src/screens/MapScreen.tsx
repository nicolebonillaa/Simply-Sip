import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ActivityIndicator,
  Linking,
  Pressable,
  StyleSheet,
  Text,
  View,
} from "react-native";
import * as Location from "expo-location";
import MapView from "react-native-maps";
import { Feather } from "@expo/vector-icons";
import { useNavigation, useRoute } from "@react-navigation/native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import DrinkMarker from "../components/DrinkMarker";
import { getLocations } from "../services/locations";
import { openDirections } from "../utils/directions";
import { useTheme, type Theme } from "../theme/ThemeProvider";
import {
  CSUN,
  CSUN_REGION,
  NEAR_CAMPUS_MILES,
  distanceInMiles,
  getNearbySpots,
} from "../data/mapData";
import type { MapSpot } from "../data/mapData";

type PermissionState = "checking" | "granted" | "denied" | "unavailable" | "skipped";
type Coords = { latitude: number; longitude: number };
type Notice = {
  icon: React.ComponentProps<typeof Feather>["name"];
  title: string;
  description: string;
  action?: string;
  onPress?: () => void;
  loading?: boolean;
};

const toCoords = (spot: MapSpot): Coords => ({
  latitude: spot.latitude,
  longitude: spot.longitude,
});

export default function MapScreen() {
  const navigation = useNavigation<any>();
  const route = useRoute<any>();
  const { theme, isDark } = useTheme();
  const styles = useMemo(() => createStyles(theme), [theme]);
  const focusOnSpot = route.params?.focusOnSpot === true;
  const insets = useSafeAreaInsets();
  const mapRef = useRef<MapView>(null);
  const centeredOnUser = useRef(false);
  const lastMarkerPress = useRef(0);
  const [permission, setPermission] =
    useState<PermissionState>(focusOnSpot ? "skipped" : "checking");
  const [canAskAgain, setCanAskAgain] = useState(true);
  const [locationUnavailable, setLocationUnavailable] = useState(false);
  const [userCoords, setUserCoords] = useState<Coords | null>(null);
  // Set only when the user is too far from campus for the pins to be nearby.
  const [milesAway, setMilesAway] = useState<number | null>(null);
  // Search Results passes its applied pins; a direct visit loads locations from the API.
  const passedSpots: MapSpot[] | undefined = Array.isArray(route.params?.spots)
    ? route.params.spots
    : undefined;
  const [apiSpots, setApiSpots] = useState<MapSpot[]>([]);
  const [spotsLoading, setSpotsLoading] = useState(passedSpots === undefined);
  const [spotsError, setSpotsError] = useState(false);
  const [retry, setRetry] = useState(0);
  const nearbySpots = passedSpots ?? apiSpots;
  // Opened from a café's page: show that café's card right away.
  const [selectedId, setSelectedId] = useState<number | null>(
    focusOnSpot && passedSpots?.length === 1 ? passedSpots[0].id : null,
  );
  const selectedSpot = nearbySpots.find((spot) => spot.id === selectedId) ?? null;
  const initialRegion = focusOnSpot && nearbySpots.length === 1
    ? {
      latitude: nearbySpots[0].latitude,
      longitude: nearbySpots[0].longitude,
      latitudeDelta: 0.012,
      longitudeDelta: 0.012,
    }
    : CSUN_REGION;

  // Frame every pin instead of always showing the fixed CSUN region.
  const fitPins = useCallback(() => {
    if (focusOnSpot || nearbySpots.length < 2 || centeredOnUser.current) return;
    mapRef.current?.fitToCoordinates?.(nearbySpots.map(toCoords), {
      edgePadding: { top: 140, right: 60, bottom: 220, left: 60 },
      animated: false,
    });
  }, [focusOnSpot, nearbySpots]);

  useEffect(() => {
    fitPins();
  }, [fitPins]);

  useEffect(() => {
    if (passedSpots !== undefined) return;

    let active = true;
    void getLocations()
      .then((locations) => {
        if (!active) return;
        const spots: MapSpot[] = locations.map((location) => ({
          id: location.id,
          name: location.name,
          address: location.address,
          latitude: location.latitude,
          longitude: location.longitude,
        }));
        setApiSpots(getNearbySpots(spots));
      })
      .catch(() => {
        if (active) setSpotsError(true);
      })
      .finally(() => {
        if (active) setSpotsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [passedSpots, retry]);

  const requestLocation = async () => {
    try {
      const result = await Location.requestForegroundPermissionsAsync();
      setCanAskAgain(result.canAskAgain);

      if (result.status !== "granted") {
        setPermission("denied");
        return;
      }

      setPermission("granted");
      try {
        const currentLocation = await Location.getCurrentPositionAsync({
          accuracy: Location.Accuracy.Balanced,
        });
        const coords: Coords = {
          latitude: currentLocation.coords.latitude,
          longitude: currentLocation.coords.longitude,
        };
        setUserCoords(coords);

        const miles = distanceInMiles(CSUN, coords);
        if (miles <= NEAR_CAMPUS_MILES) {
          // Near campus: follow the user, as before.
          centeredOnUser.current = true;
          mapRef.current?.animateToRegion(
            {
              ...coords,
              latitudeDelta: CSUN_REGION.latitudeDelta,
              longitudeDelta: CSUN_REGION.longitudeDelta,
            },
            500,
          );
        } else {
          // Far away: stay on the cafés and explain why.
          setMilesAway(Math.round(miles));
        }
      } catch {
        setLocationUnavailable(true);
      }
    } catch {
      setPermission("unavailable");
    }
  };

  const retryLocation = () => {
    setPermission("checking");
    setLocationUnavailable(false);
    void requestLocation();
  };

  const retrySpots = () => {
    setSpotsLoading(true);
    setSpotsError(false);
    setApiSpots([]);
    setRetry((value) => value + 1);
  };

  useEffect(() => {
    if (!focusOnSpot) void Promise.resolve().then(requestLocation);
  }, [focusOnSpot]);

  const goToMyLocation = () => {
    if (!userCoords) return;
    centeredOnUser.current = true;
    setMilesAway(null);
    mapRef.current?.animateToRegion(
      {
        ...userCoords,
        latitudeDelta: CSUN_REGION.latitudeDelta,
        longitudeDelta: CSUN_REGION.longitudeDelta,
      },
      500,
    );
  };

  // Show one actionable notice at a time. Café loading/errors take priority;
  // the map and any selected café card remain visible underneath.
  const notice: Notice | null = spotsError
    ? {
        icon: "wifi-off",
        title: "Couldn’t load cafés",
        description: "Check your connection and try again.",
        action: "Retry locations",
        onPress: retrySpots,
      }
    : spotsLoading
      ? {
          icon: "map-pin",
          title: "Finding nearby cafés",
          description: "Loading café locations…",
          loading: true,
        }
      : nearbySpots.length === 0
        ? {
            icon: "coffee",
            title: "No cafés nearby",
            description: "No nearby cafés match these results.",
          }
        : permission === "checking"
          ? {
              icon: "navigation",
              title: "Checking location",
              description: "Finding your position near CSUN…",
              loading: true,
            }
          : permission === "denied"
            ? {
                icon: "navigation",
                title: "Location is off",
                description: "The map is centered on CSUN. You can still browse cafés.",
                action: canAskAgain ? "Try location" : "Open Settings",
                onPress: canAskAgain ? retryLocation : () => { void Linking.openSettings(); },
              }
            : permission === "unavailable" || locationUnavailable
              ? {
                  icon: "navigation",
                  title: "Location unavailable",
                  description: "The map is centered on CSUN. You can still browse cafés.",
                  action: "Try location",
                  onPress: retryLocation,
                }
              : milesAway !== null
                ? {
                    icon: "map-pin",
                    title: "Showing cafés near CSUN",
                    description: `You're about ${milesAway} mi away.`,
                    action: "Use my location anyway",
                    onPress: goToMyLocation,
                  }
                : null;

  const spotMiles = selectedSpot ? distanceInMiles(CSUN, selectedSpot) : 0;

  return (
    <View style={styles.screen}>
      <MapView
        ref={mapRef}
        style={styles.map}
        initialRegion={initialRegion}
        userInterfaceStyle={isDark ? "dark" : "light"}
        showsUserLocation={permission === "granted"}
        showsMyLocationButton={permission === "granted"}
        onMapReady={fitPins}
        onPress={() => {
          if (Date.now() - lastMarkerPress.current < 400) return;
          setSelectedId(null);
        }}
      >
        {nearbySpots.map((spot) => (
          <DrinkMarker
            key={spot.id}
            spot={spot}
            selected={spot.id === selectedId}
            onPress={() => {
              lastMarkerPress.current = Date.now();
              setSelectedId(spot.id);
            }}
          />
        ))}
      </MapView>

      {notice && (
        <View style={[styles.notice, { top: insets.top + 8 }]}>
          <View style={styles.noticeIcon}>
            {notice.loading ? (
              <ActivityIndicator size="small" color={theme.icon} />
            ) : (
              <Feather name={notice.icon} size={19} color={theme.icon} />
            )}
          </View>
          <View style={styles.noticeContent}>
            <Text style={styles.noticeTitle} accessibilityRole={spotsError ? "alert" : undefined}>
              {notice.title}
            </Text>
            <Text style={styles.noticeDescription}>{notice.description}</Text>
            {notice.onPress && notice.action && (
              <Pressable
                onPress={notice.onPress}
                accessibilityRole="button"
                accessibilityLabel={notice.action}
                hitSlop={8}
                style={styles.noticeAction}
              >
                <Text style={styles.noticeActionText}>{notice.action} →</Text>
              </Pressable>
            )}
          </View>
        </View>
      )}

      <Pressable
        style={[styles.closeButton, { top: insets.top + 8 }]}
        onPress={() => navigation.goBack()}
        accessibilityRole="button"
        accessibilityLabel="Close map"
        hitSlop={8}
      >
        <Feather name="x" size={22} color={theme.icon} />
      </Pressable>

      {selectedSpot && (
        <View style={[styles.card, { bottom: Math.max(insets.bottom, 12) + (focusOnSpot ? 16 : 100) }]}>
          <View style={styles.cardHeader}>
            <Text style={styles.cardTitle}>{selectedSpot.name}</Text>
            {!!selectedSpot.address && (
              <Text style={styles.cardSubtitle}>{selectedSpot.address}</Text>
            )}
          </View>

          <View style={styles.chipRow}>
            <View style={styles.chip}>
              <Text style={styles.chipText}>{`${spotMiles.toFixed(1)} mi from CSUN`}</Text>
            </View>
          </View>

          <View style={styles.buttonRow}>
            {!focusOnSpot && (
              <Pressable
                style={styles.primaryButton}
                onPress={() => navigation.navigate("CafeDetails", { locationId: selectedSpot.id })}
                accessibilityRole="button"
              >
                <Text style={styles.primaryButtonText}>View café</Text>
              </Pressable>
            )}
            <Pressable
              style={focusOnSpot ? styles.primaryButton : styles.secondaryButton}
              onPress={() => { void openDirections(selectedSpot); }}
              accessibilityRole="button"
            >
              <Text
                style={focusOnSpot ? styles.primaryButtonText : styles.secondaryButtonText}
              >
                Directions
              </Text>
            </Pressable>
          </View>
        </View>
      )}
    </View>
  );
}

const createStyles = (theme: Theme) =>
  StyleSheet.create({
    screen: {
      flex: 1,
    },
    map: {
      flex: 1,
    },
    notice: {
      position: "absolute",
      left: 16,
      right: 72,
      flexDirection: "row",
      alignItems: "flex-start",
      gap: 11,
      padding: 14,
      borderRadius: 17,
      borderWidth: 1,
      borderColor: theme.divider,
      backgroundColor: theme.background,
      shadowColor: "#000",
      shadowOpacity: 0.12,
      shadowRadius: 12,
      shadowOffset: { width: 0, height: 5 },
      elevation: 5,
    },
    noticeIcon: {
      width: 35,
      height: 35,
      borderRadius: 11,
      backgroundColor: theme.chip,
      alignItems: "center",
      justifyContent: "center",
    },
    noticeContent: { flex: 1 },
    noticeTitle: {
      fontSize: 14,
      fontWeight: "700",
      color: theme.text,
      marginBottom: 3,
    },
    noticeDescription: {
      fontSize: 12,
      lineHeight: 17,
      color: theme.subtext,
    },
    noticeAction: {
      alignSelf: "flex-start",
      minHeight: 34,
      justifyContent: "center",
      marginTop: 3,
    },
    noticeActionText: {
      fontSize: 13,
      fontWeight: "700",
      color: theme.button,
    },
    closeButton: {
      position: "absolute",
      right: 16,
      width: 44,
      height: 44,
      borderRadius: 22,
      backgroundColor: theme.background,
      borderWidth: 1,
      borderColor: theme.divider,
      alignItems: "center",
      justifyContent: "center",
      shadowColor: "#000",
      shadowOpacity: 0.15,
      shadowRadius: 6,
      shadowOffset: { width: 0, height: 2 },
    },
    card: {
      position: "absolute",
      left: 16,
      right: 16,
      padding: 20,
      gap: 14,
      borderRadius: 22,
      borderWidth: 1,
      borderColor: theme.divider,
      backgroundColor: theme.background,
      shadowColor: "#000",
      shadowOpacity: 0.2,
      shadowRadius: 16,
      shadowOffset: { width: 0, height: 6 },
    },
    cardHeader: {
      gap: 4,
    },
    cardTitle: {
      fontSize: 22,
      fontWeight: "700",
      color: theme.text,
    },
    cardSubtitle: {
      fontSize: 14,
      color: theme.subtext,
    },
    chipRow: {
      flexDirection: "row",
      flexWrap: "wrap",
      gap: 8,
    },
    chip: {
      paddingVertical: 6,
      paddingHorizontal: 12,
      borderRadius: 999,
      backgroundColor: theme.chip,
    },
    chipText: {
      fontSize: 13,
      fontWeight: "600",
      color: theme.chipText,
    },
    buttonRow: {
      flexDirection: "row",
      gap: 10,
    },
    primaryButton: {
      flex: 1,
      height: 48,
      borderRadius: 10,
      alignItems: "center",
      justifyContent: "center",
      backgroundColor: theme.button,
    },
    primaryButtonText: {
      fontSize: 16,
      fontWeight: "700",
      color: theme.buttonText,
    },
    secondaryButton: {
      flex: 1,
      height: 48,
      borderRadius: 10,
      borderWidth: 1.5,
      borderColor: theme.button,
      alignItems: "center",
      justifyContent: "center",
    },
    secondaryButtonText: {
      fontSize: 16,
      fontWeight: "700",
      color: theme.button,
    },
  });
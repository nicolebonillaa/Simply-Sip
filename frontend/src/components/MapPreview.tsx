import React from "react";
import { Pressable, StyleSheet, Text, View, type StyleProp, type ViewStyle } from "react-native";
import MapView, { Marker } from "react-native-maps";
import { Ionicons } from "@expo/vector-icons";
import { CSUN_REGION, MapSpot } from "../data/mapData";
import { useTheme } from "../theme/ThemeProvider";
import { useDeviceLocation } from "../location/DeviceLocationContext";

type Props = {
  spots: MapSpot[];
  onPress: () => void;
  style?: StyleProp<ViewStyle>;
};

export default function MapPreview({ spots, onPress, style }: Props) {
  const { theme } = useTheme();
  const { coords } = useDeviceLocation();
  const region = spots.length === 1
    ? {
        latitude: spots[0].latitude,
        longitude: spots[0].longitude,
        latitudeDelta: 0.012,
        longitudeDelta: 0.012,
      }
    : CSUN_REGION;

  return (
    <View style={[styles.container, style]}>
      <MapView
        style={styles.map}
        initialRegion={region}
        scrollEnabled={false}
        zoomEnabled={false}
        rotateEnabled={false}
        pitchEnabled={false}
        pointerEvents="none"
        showsUserLocation={coords !== null}
      >
        {spots.map((spot) => (
          <Marker key={spot.id} coordinate={{ latitude: spot.latitude, longitude: spot.longitude }}>
            <View style={[styles.previewPin, { backgroundColor: theme.background, borderColor: theme.button }]}>
              <Ionicons name="cafe" size={15} color={theme.button} />
            </View>
          </Marker>
        ))}
      </MapView>

      <Pressable style={styles.overlay} onPress={onPress}>
        <Text style={styles.overlayText}>View map ↗</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    height: 220,
    marginVertical: 16,
    overflow: "hidden",
    borderRadius: 12,
  },
  map: {
    flex: 1,
  },
  overlay: {
    position: "absolute",
    right: 12,
    bottom: 12,
    padding: 10,
    borderRadius: 8,
    backgroundColor: "white",
  },
  overlayText: {
    fontWeight: "600",
  },
  previewPin: {
    width: 31, height: 31, borderRadius: 16, borderWidth: 2,
    alignItems: "center", justifyContent: "center",
  },
});

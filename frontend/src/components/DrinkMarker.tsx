import React, { useEffect, useState } from "react";
import { StyleSheet, Text, View } from "react-native";
import { Marker } from "react-native-maps";
import { MapSpot } from "../data/mapData";
import { useTheme } from "../theme/ThemeProvider";

type Props = {
  spot: MapSpot;
  selected?: boolean;
  onPress?: () => void;
};

// Pill-style label pin, like the mockup. The café details show in the map
// screen's bottom card, so there is no native callout here.
export default function DrinkMarker({ spot, selected = false, onPress }: Props) {
  const { theme } = useTheme();
  // Custom marker views are captured as an image. Keep tracking on briefly
  // after anything changes so the new look is captured, then turn it off.
  const [tracksViewChanges, setTracksViewChanges] = useState(true);

  useEffect(() => {
    setTracksViewChanges(true);
    const timer = setTimeout(() => setTracksViewChanges(false), 400);
    return () => clearTimeout(timer);
  }, [selected, spot.name, theme]);

  return (
    <Marker
      identifier={String(spot.id)}
      coordinate={{
        latitude: spot.latitude,
        longitude: spot.longitude,
      }}
      anchor={{ x: 0.5, y: 0.5 }}
      zIndex={selected ? 2 : 1}
      tracksViewChanges={tracksViewChanges}
      onPress={onPress}
    >
      <View
        style={[
          styles.pill,
          {
            backgroundColor: selected ? theme.button : theme.background,
            borderColor: selected ? theme.button : theme.divider,
          },
        ]}
      >
        <Text
          numberOfLines={2}
          style={[styles.label, { color: selected ? theme.buttonText : theme.text }]}
        >
          {spot.name}
        </Text>
      </View>
    </Marker>
  );
}

const styles = StyleSheet.create({
  pill: {
    maxWidth: 140,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 16,
    borderWidth: 1,
    shadowColor: "#000",
    shadowOpacity: 0.15,
    shadowRadius: 4,
    shadowOffset: { width: 0, height: 2 },
  },
  label: {
    fontSize: 13,
    fontWeight: "600",
    textAlign: "center",
  },
});
import React, { createContext, useCallback, useContext, useEffect, useRef, useState } from "react";
import { AppState } from "react-native";
import * as Location from "expo-location";
import type { LatLng } from "../utils/filters";

type LocationStatus = "checking" | "granted" | "denied" | "unavailable";
type DeviceLocation = {
  coords: LatLng | null;
  status: LocationStatus;
  canAskAgain: boolean;
  refresh: () => Promise<void>;
};

const Context = createContext<DeviceLocation | null>(null);

export function DeviceLocationProvider({ children }: { children: React.ReactNode }) {
  const [coords, setCoords] = useState<LatLng | null>(null);
  const [status, setStatus] = useState<LocationStatus>("checking");
  const [canAskAgain, setCanAskAgain] = useState(true);
  const mounted = useRef(true);
  const inFlight = useRef<Promise<void> | null>(null);

  const locate = useCallback((ask: boolean): Promise<void> => {
    if (inFlight.current) return inFlight.current;
    const task = (async () => {
      try {
        const permission = ask
          ? await Location.requestForegroundPermissionsAsync()
          : await Location.getForegroundPermissionsAsync();
        if (mounted.current) setCanAskAgain(permission.canAskAgain);
        if (permission.status !== "granted") {
          if (mounted.current) { setCoords(null); setStatus("denied"); }
          return;
        }
        const position = await Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.Balanced });
        if (mounted.current) {
          setCoords({ latitude: position.coords.latitude, longitude: position.coords.longitude });
          setStatus("granted");
        }
      } catch {
        if (mounted.current) { setCoords(null); setStatus("unavailable"); }
      }
    })();
    inFlight.current = task;
    void task.finally(() => { if (inFlight.current === task) inFlight.current = null; });
    return task;
  }, []);

  useEffect(() => {
    mounted.current = true;
    void locate(true);
    const listener = AppState.addEventListener("change", (state) => {
      if (state === "active") void locate(false);
    });
    return () => { mounted.current = false; listener.remove(); };
  }, [locate]);

  const refresh = useCallback(async () => {
    setStatus("checking");
    await locate(true);
  }, [locate]);

  return <Context.Provider value={{ coords, status, canAskAgain, refresh }}>{children}</Context.Provider>;
}

export function useDeviceLocation(): DeviceLocation {
  const value = useContext(Context);
  if (!value) throw new Error("DeviceLocationProvider is missing");
  return value;
}

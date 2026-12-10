/**
 * Simply Sip App
 *
 * @format
 */

import React from "react";
import RootNavigator from "./src/navigation/RootNavigator";
import { ThemeProvider } from "./src/theme/ThemeProvider";
import { AuthProvider } from "./src/auth/AuthContext";
import { FavoritesProvider } from "./src/favorites/FavoritesContext";
import { DeviceLocationProvider } from "./src/location/DeviceLocationContext";

function App(): React.JSX.Element {
  return (
    <AuthProvider>
      <FavoritesProvider>
        <ThemeProvider>
          <DeviceLocationProvider>
            <RootNavigator />
          </DeviceLocationProvider>
        </ThemeProvider>
      </FavoritesProvider>
    </AuthProvider>
  );
}

export default App;

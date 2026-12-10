// app.json supplies the base Expo configuration.
module.exports = ({ config }) => {
  const iosClientId = process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID;
  const match = iosClientId?.match(/^([^.]+)\.apps\.googleusercontent\.com$/);

  if (iosClientId && !match) {
    throw new Error(
      "EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID is not a valid iOS OAuth client ID."
    );
  }

  return {
    ...config,
    plugins: [
      ...(config.plugins ?? []),
      [
        "expo-build-properties",
        { ios: { enableSceneSupport: true } },
      ],
      ...(match
        ? [
            [
              "@react-native-google-signin/google-signin",
              {
                iosUrlScheme: `com.googleusercontent.apps.${match[1]}`,
              },
            ],
          ]
        : []),
    ],
  };
};

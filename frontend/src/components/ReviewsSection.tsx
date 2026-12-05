//  ReviewsSection.tsx

import React, { useMemo, useState } from "react";
import {
    ActivityIndicator, Alert, Pressable, StyleSheet, Text, TextInput, View
} from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { Theme, useTheme } from "../theme/ThemeProvider";

// The fields this section reads from a review returned by the API.
export type ReviewItem = {
    id: number | string;
    username?: string | null;
    rating: number;
    feedback?: string | null;
    createdAt?: string | null;
};

type ReviewSort = "recent" | "highest" | "lowest";

type Props = {
    reviews: ReviewItem[];
    loading: boolean;
    error: boolean;
    onRetry: () => void;
    signedIn: boolean;
    saving: boolean;
    // Resolves true when the review was saved, so the form can close.
    onSubmit: (rating: number, feedback: string) => Promise<boolean>;
};

const GOLD = "#C58B16";
const PAGE_SIZE = 2;
const MAX_FEEDBACK = 2000;

const SORT_OPTIONS: { key: ReviewSort; label: string; a11y: string }[] = [
    { key: "recent", label: "Recent", a11y: "Sort by most recent" },
    { key: "highest", label: "Highest", a11y: "Sort by highest rated" },
    { key: "lowest", label: "Lowest", a11y: "Sort by lowest rated" },
];

const starText = (value: number) => {
    const filled = Math.max(0, Math.min(5, Math.round(value)));
    return "★".repeat(filled) + "☆".repeat(5 - filled);
};

const reviewTime = (item: ReviewItem) =>
    (item.createdAt ? Date.parse(item.createdAt) : NaN) || Number(item.id) || 0;

function whenText(iso?: string | null): string {
    if (!iso) return "";
    const time = Date.parse(iso);
    if (Number.isNaN(time)) return "";
    const date = new Date(time);
    const now = new Date();
    const startOfDay = (value: Date) =>
        new Date(value.getFullYear(), value.getMonth(), value.getDate()).getTime();
    const days = Math.round((startOfDay(now) - startOfDay(date)) / 86400000);
    if (days === 0) return "Today";
    if (days === 1) return "Yesterday";
    return date.toLocaleDateString(undefined, {
        month: "short",
        day: "numeric",
        year: date.getFullYear() === now.getFullYear() ? undefined : "numeric",
    });
}

export default function ReviewsSection({
    reviews, loading, error, onRetry, signedIn, saving, onSubmit
}: Props) {
    const { theme } = useTheme();
    const styles = useMemo(() => makeStyles(theme), [theme]);
    const [rating, setRating] = useState(0);
    const [feedback, setFeedback] = useState("");
    const [focused, setFocused] = useState(false);
    const [posted, setPosted] = useState<number | null>(null);
    const [sort, setSort] = useState<ReviewSort>("recent");
    const [visible, setVisible] = useState(PAGE_SIZE);

    const count = reviews.length;
    const average = count
        ? reviews.reduce((total, item) => total + item.rating, 0) / count
        : null;

    const sorted = useMemo(
        () => [...reviews].sort((first, second) =>
            sort === "highest"
                ? second.rating - first.rating || reviewTime(second) - reviewTime(first)
                : sort === "lowest"
                    ? first.rating - second.rating || reviewTime(second) - reviewTime(first)
                    : reviewTime(second) - reviewTime(first)
        ),
        [reviews, sort]
    );

    async function submit() {
        if (!rating) {
            Alert.alert("Choose a star rating", "Tap a star before posting your review.");
            return;
        }
        const saved = await onSubmit(rating, feedback.trim());
        if (saved) {
            setPosted(rating);
            setRating(0);
            setFeedback("");
            setSort("recent");
            setVisible(PAGE_SIZE);
        }
    }

    return (
        <View>
            <View style={styles.head}>
                <Text style={styles.title}>Reviews</Text>
                {average != null && (
                    <Text style={styles.headNote}>
                        {average.toFixed(1)} · {count} {count === 1 ? "rating" : "ratings"}
                    </Text>
                )}
            </View>

            {signedIn ? (
                <View style={styles.rateRow}>
                    <Text style={styles.rateHint}>
                        {posted ? "Thanks for rating" : rating ? "Your rating" : "Rate this drink"}
                    </Text>

                    {posted ? (
                        <Text style={styles.done}>
                            You gave this {starText(posted)}. Your review is in the list below.
                        </Text>
                    ) : (
                        <>
                            <View style={styles.pickerRow}>
                                {[1, 2, 3, 4, 5].map(star => (
                                    <Pressable
                                        key={star}
                                        onPress={() => setRating(star)}
                                        hitSlop={4}
                                        style={styles.pickerStar}
                                        accessibilityRole="button"
                                        accessibilityState={{ selected: rating === star }}
                                        accessibilityLabel={`Rate ${star} ${star === 1 ? "star" : "stars"}`}
                                    >
                                        <Ionicons
                                            name="star"
                                            size={32}
                                            color={star <= rating ? GOLD : theme.subtext}
                                            style={star <= rating ? undefined : styles.starOff}
                                        />
                                    </Pressable>
                                ))}
                            </View>

                            {rating > 0 && (
                                <View style={styles.form}>
                                    <TextInput
                                        style={[styles.input, focused && styles.inputFocused]}
                                        multiline
                                        maxLength={MAX_FEEDBACK}
                                        value={feedback}
                                        onChangeText={setFeedback}
                                        onFocus={() => setFocused(true)}
                                        onBlur={() => setFocused(false)}
                                        placeholder="What stood out? (optional)"
                                        placeholderTextColor={theme.subtext}
                                        accessibilityLabel="Review feedback"
                                    />
                                    <View style={styles.formFooter}>
                                        <Pressable
                                            style={[styles.postButton, saving && styles.postButtonBusy]}
                                            onPress={() => { void submit(); }}
                                            disabled={saving}
                                            accessibilityRole="button"
                                            accessibilityLabel="Post review"
                                        >
                                            <Text style={styles.postButtonText}>
                                                {saving ? "Posting…" : "Post review"}
                                            </Text>
                                        </Pressable>
                                    </View>
                                </View>
                            )}
                        </>
                    )}
                </View>
            ) : (
                <View style={styles.signedOut}>
                    <Text style={styles.signedOutText}>
                        <Text style={styles.signedOutBold}>Sign in to rate this drink.</Text>
                        {" "}Open Profile to log in, then come back.
                    </Text>
                </View>
            )}

            {loading ? (
                <ActivityIndicator
                    color={theme.icon}
                    style={styles.loader}
                    accessibilityLabel="Loading reviews"
                />
            ) : error ? (
                <Pressable
                    onPress={onRetry}
                    accessibilityRole="button"
                    accessibilityLabel="Retry loading reviews"
                >
                    <Text style={styles.empty}>Couldn’t load reviews. Tap to try again.</Text>
                </Pressable>
            ) : count === 0 ? (
                <Text style={styles.empty}>
                    {signedIn
                        ? "No reviews yet. Be the first to share what you thought."
                        : "No reviews yet."}
                </Text>
            ) : (
                <View>
                    {count > 1 && (
                        <View style={styles.sortRow}>
                            {SORT_OPTIONS.map(option => (
                                <Pressable
                                    key={option.key}
                                    onPress={() => { setSort(option.key); setVisible(PAGE_SIZE); }}
                                    hitSlop={8}
                                    accessibilityRole="button"
                                    accessibilityLabel={option.a11y}
                                >
                                    <Text
                                        style={[
                                            styles.sortText,
                                            sort === option.key && styles.sortTextActive,
                                        ]}
                                    >
                                        {option.label}
                                    </Text>
                                </Pressable>
                            ))}
                        </View>
                    )}

                    {sorted.slice(0, visible).map(item => (
                        <View key={item.id} style={styles.review}>
                            <View style={styles.reviewTop}>
                                <Text style={styles.reviewName} numberOfLines={1}>
                                    {item.username?.trim() || "Anonymous"}
                                </Text>
                                <Text style={styles.reviewTime}>{whenText(item.createdAt)}</Text>
                            </View>
                            <Text
                                style={styles.reviewStars}
                                accessibilityLabel={`${item.rating} out of 5 stars`}
                            >
                                {starText(item.rating)}
                            </Text>
                            {!!item.feedback && (
                                <Text style={styles.reviewBody}>{item.feedback}</Text>
                            )}
                        </View>
                    ))}

                    {visible < sorted.length && (
                        <Pressable
                            style={styles.moreButton}
                            onPress={() => setVisible(value => value + PAGE_SIZE)}
                            accessibilityRole="button"
                            accessibilityLabel="Show more reviews"
                        >
                            <Text style={styles.moreText}>
                                View {Math.min(PAGE_SIZE, sorted.length - visible)} more{" "}
                                {sorted.length - visible === 1 ? "review" : "reviews"}
                            </Text>
                        </Pressable>
                    )}
                </View>
            )}
        </View>
    );
}

const makeStyles = (theme: Theme) =>
    StyleSheet.create({
        head: {
            flexDirection: "row",
            justifyContent: "space-between",
            alignItems: "baseline",
            marginTop: 34
        },
        title: {
            fontSize: 17,
            fontWeight: "700",
            color: theme.text
        },
        headNote: {
            fontSize: 13,
            color: theme.subtext
        },

        // Rating row (stars + optional feedback)
        rateRow: {
            marginTop: 16,
            paddingTop: 14,
            paddingBottom: 16,
            borderTopWidth: 1,
            borderBottomWidth: 1,
            borderColor: theme.divider
        },
        rateHint: {
            fontSize: 13,
            color: theme.subtext,
            marginBottom: 8
        },
        pickerRow: {
            flexDirection: "row",
            gap: 4
        },
        pickerStar: { padding: 2 },
        starOff: { opacity: 0.35 },
        done: {
            fontSize: 14,
            lineHeight: 21,
            color: theme.text
        },
        form: { marginTop: 14 },
        input: {
            minHeight: 84,
            backgroundColor: theme.background,
            color: theme.text,
            borderWidth: 1,
            borderColor: theme.inputBorder,
            borderRadius: 10,
            paddingHorizontal: 12,
            paddingVertical: 11,
            fontSize: 14,
            textAlignVertical: "top"
        },
        inputFocused: { borderColor: theme.icon },
        formFooter: {
            flexDirection: "row",
            justifyContent: "flex-end",
            marginTop: 10
        },
        postButton: {
            backgroundColor: theme.button,
            borderRadius: 20,
            paddingHorizontal: 20,
            paddingVertical: 10
        },
        postButtonBusy: { opacity: 0.6 },
        postButtonText: {
            color: theme.buttonText,
            fontSize: 14,
            fontWeight: "700"
        },

        // Signed out
        signedOut: {
            marginTop: 16,
            paddingVertical: 16,
            borderTopWidth: 1,
            borderBottomWidth: 1,
            borderColor: theme.divider
        },
        signedOutText: {
            fontSize: 14,
            lineHeight: 21,
            color: theme.subtext
        },
        signedOutBold: {
            fontWeight: "700",
            color: theme.text
        },

        // List
        loader: { marginVertical: 18 },
        empty: {
            fontSize: 14,
            lineHeight: 21,
            color: theme.subtext,
            marginTop: 14
        },
        sortRow: {
            flexDirection: "row",
            gap: 16,
            paddingTop: 14
        },
        sortText: {
            fontSize: 13,
            color: theme.subtext
        },
        sortTextActive: {
            color: theme.text,
            fontWeight: "700",
            textDecorationLine: "underline"
        },
        review: {
            paddingVertical: 15,
            borderBottomWidth: 1,
            borderBottomColor: theme.divider
        },
        reviewTop: {
            flexDirection: "row",
            justifyContent: "space-between",
            alignItems: "baseline",
            gap: 10
        },
        reviewName: {
            flex: 1,
            fontSize: 14,
            fontWeight: "700",
            color: theme.text
        },
        reviewTime: {
            fontSize: 12,
            color: theme.subtext
        },
        reviewStars: {
            fontSize: 13,
            letterSpacing: 1,
            color: GOLD,
            marginTop: 3,
            marginBottom: 5
        },
        reviewBody: {
            fontSize: 14,
            lineHeight: 21,
            color: theme.text
        },
        moreButton: {
            alignSelf: "center",
            justifyContent: "center",
            minHeight: 44,
            paddingHorizontal: 12,
            marginTop: 6
        },
        moreText: {
            fontSize: 14,
            fontWeight: "700",
            color: theme.icon,
            textDecorationLine: "underline"
        }
    });
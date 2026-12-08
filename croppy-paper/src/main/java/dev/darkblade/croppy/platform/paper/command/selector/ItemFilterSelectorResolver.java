package dev.darkblade.croppy.platform.paper.command.selector;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemCategory;
import dev.darkblade.croppy.api.item.ItemCategoryRegistry;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemRegistry;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Resolves item selector tokens for {@code /croppy item update}:
 * {@code namespace:id}, {@code @all}, {@code @hand}, {@code @<category>}, and {@code @<namespace>}.
 */
public final class ItemFilterSelectorResolver {

    public record ItemFilterSelection(
            String rawToken,
            boolean handOnly,
            Predicate<Key> filter,
            String errorMessage
    ) {
        public boolean isSuccess() {
            return errorMessage == null && filter != null;
        }
    }

    private ItemFilterSelectorResolver() {
    }

    public static ItemFilterSelection resolve(
            String rawToken,
            ItemRegistry itemRegistry,
            ItemCategoryRegistry categoryRegistry
    ) {
        if (rawToken == null || rawToken.isBlank()) {
            return new ItemFilterSelection(rawToken, false, null, "Item selector cannot be empty.");
        }
        if (itemRegistry == null) {
            return new ItemFilterSelection(rawToken, false, null, "Item registry is not initialized.");
        }
        String token = rawToken.trim();

        if (token.startsWith("@")) {
            String body = token.substring(1).trim().toLowerCase(Locale.ROOT);
            if (body.isEmpty()) {
                return new ItemFilterSelection(token, false, null, "Invalid item selector: '" + token + "'");
            }
            if ("all".equals(body)) {
                return new ItemFilterSelection(token, false, k -> true, null);
            }
            if ("hand".equals(body)) {
                return new ItemFilterSelection(token, true, k -> true, null);
            }

            // 1. Check registered item categories (supports @beverages or @croppy:beverages)
            String matchedCategory = matchCategory(body, itemRegistry, categoryRegistry);
            if (matchedCategory != null) {
                final String catFinal = matchedCategory;
                Predicate<Key> catFilter = key -> itemRegistry.get(key)
                        .map(def -> def.category().equalsIgnoreCase(catFinal))
                        .orElse(false);
                return new ItemFilterSelection(token, false, catFilter, null);
            }

            // 2. Check registered item namespaces (e.g. @brewery, @croppy)
            Set<String> namespaces = collectNamespaces(itemRegistry);
            if (namespaces.contains(body)) {
                final String nsFinal = body;
                return new ItemFilterSelection(token, false, key -> key.namespace().equalsIgnoreCase(nsFinal), null);
            }

            return new ItemFilterSelection(token, false, null, "Unknown item selector: '" + token + "'");
        }

        // Single item key: namespace:id
        Key parsedKey;
        try {
            parsedKey = Key.parse(token);
        } catch (IllegalArgumentException e) {
            return new ItemFilterSelection(token, false, null, "Invalid item key format: '" + token + "'");
        }
        Optional<ItemDefinition> defOpt = itemRegistry.get(parsedKey);
        if (defOpt.isEmpty()) {
            return new ItemFilterSelection(token, false, null, "Unknown item: '" + parsedKey.asString() + "'");
        }
        final Key exactKey = parsedKey;
        return new ItemFilterSelection(token, false, key -> key.equals(exactKey), null);
    }

    public static List<String> suggestions(ItemRegistry itemRegistry, ItemCategoryRegistry categoryRegistry) {
        Set<String> result = new LinkedHashSet<>();
        result.add("@all");
        result.add("@hand");
        if (itemRegistry != null) {
            for (String category : itemRegistry.getCategories()) {
                result.add("@" + category.toLowerCase(Locale.ROOT));
            }
            if (categoryRegistry != null) {
                for (ItemCategory cat : categoryRegistry.values()) {
                    String val = cat.getKey().value().toLowerCase(Locale.ROOT);
                    if (!"all".equals(val)) {
                        result.add("@" + val);
                    }
                }
            }
            for (String ns : collectNamespaces(itemRegistry)) {
                result.add("@" + ns);
            }
            for (ItemDefinition def : itemRegistry.values()) {
                result.add(def.key().asString());
            }
        }
        return new ArrayList<>(result);
    }

    private static String matchCategory(
            String body,
            ItemRegistry itemRegistry,
            ItemCategoryRegistry categoryRegistry
    ) {
        String normalized = body.contains(":") ? body.substring(body.indexOf(':') + 1) : body;
        for (String existing : itemRegistry.getCategories()) {
            if (existing.equalsIgnoreCase(normalized) || existing.equalsIgnoreCase(body)) {
                return existing;
            }
        }
        if (categoryRegistry != null) {
            for (ItemCategory cat : categoryRegistry.values()) {
                if (cat.getKey().asString().equalsIgnoreCase(body)
                        || cat.getKey().value().equalsIgnoreCase(normalized)) {
                    return cat.getKey().value();
                }
            }
        }
        return null;
    }

    private static Set<String> collectNamespaces(ItemRegistry itemRegistry) {
        Set<String> namespaces = new LinkedHashSet<>();
        for (ItemDefinition def : itemRegistry.values()) {
            namespaces.add(def.key().namespace().toLowerCase(Locale.ROOT));
        }
        return namespaces;
    }
}

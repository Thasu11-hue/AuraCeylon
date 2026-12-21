package com.auraceylon.auraceylon.service;

import com.auraceylon.auraceylon.entity.ProductSubmission;
import com.auraceylon.auraceylon.repository.ProductSubmissionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

/**
 * Shop-side read model.
 *
 * Only the 17 canonical Aura Ceylon spices are listed on the shop — any
 * submission whose name doesn't map to one of them is silently ignored.
 * This matches the dropdown on the farmer submission form, so what a farmer
 * picks there is exactly what the shop displays.
 */
@Service
public class ShopService {

    @Autowired
    private ProductSubmissionRepository submissionRepo;

    // ── CANONICAL SPICE CATALOGUE ─────────────────────────────────────────
    //
    // Insertion order defines the order spice cards appear on the shop grid.
    // Each canonical spice has:
    //   - a canonical display name (exactly as farmers see in the dropdown)
    //   - a list of lowercase "aliases" used to canonicalize legacy /
    //     farmer-typed variants (e.g. "Black Pepper" → "Pepper")
    //   - a dedicated stock image URL (used when no farmer has uploaded one)
    //   - a default category and a rating / review count for the card.
    //
    // All image URLs are stable Unsplash CDN photo links.
    private record SpiceDef(
            String  canonical,
            List<String> aliases,
            String  image,
            String  defaultCategory,
            double  rating,
            int     reviewCount
    ) {}

    private static final LinkedHashMap<String, SpiceDef> CATALOGUE = new LinkedHashMap<>();
    static {
        // Images live under /src/main/resources/static/images/spices/<slug>.jpg
        // and are served by Spring from the /images/spices/<slug>.jpg URL.
        add("Coriander",
            List.of("coriander", "dhania", "kothamalli"),
            "/images/spices/coriander.jpg",
            "Ground Spices", 4.2, 112);

        add("Cumin",
            List.of("cumin", "jeera"),
            "/images/spices/cumin.jpg",
            "Ground Spices", 4.3, 145);

        add("Fennel",
            List.of("fennel", "sombu", "perumcheerakam"),
            "/images/spices/fennel.jpg",
            "Seeds", 4.1, 56);

        add("Chili",
            List.of("chili", "chilli", "chillies", "chilies", "miris"),
            "/images/spices/chili.jpg",
            "Ground Spices", 4.4, 178);

        add("Fenugreek",
            List.of("fenugreek", "uluhal", "methi"),
            "/images/spices/fenugreek.jpg",
            "Seeds", 4.0, 43);

        add("Mustard",
            List.of("mustard", "aba", "rai"),
            "/images/spices/mustard.jpg",
            "Seeds", 4.2, 89);

        add("Cinnamon",
            List.of("cinnamon", "kurundu", "alba"),
            "/images/spices/cinnamon.jpg",
            "Whole Spices", 4.9, 341);

        add("Cardamom",
            List.of("cardamom", "elaichi", "enasal"),
            "/images/spices/cardamom.jpg",
            "Whole Spices", 4.7, 156);

        add("Clove",
            List.of("clove", "cloves", "karabu"),
            "/images/spices/clove.jpg",
            "Whole Spices", 4.6, 98);

        add("Pandan Leaves (Rempe)",
            List.of("pandan", "rampe", "rempe"),
            "/images/spices/pandan.jpg",
            "Herbs & Leaves", 4.4, 52);

        add("Curry Leaves",
            List.of("curry leaf", "curry leaves", "karapincha"),
            "/images/spices/curry-leaves.jpg",
            "Herbs & Leaves", 4.6, 91);

        add("Pepper",
            List.of("pepper", "black pepper", "white pepper", "gammiris"),
            "/images/spices/pepper.jpg",
            "Whole Spices", 4.8, 284);

        add("Ginger",
            List.of("ginger", "inguru"),
            "/images/spices/ginger.jpg",
            "Roots & Barks", 4.3, 134);

        add("Nutmeg",
            List.of("nutmeg", "sadikka"),
            "/images/spices/nutmeg.jpg",
            "Whole Spices", 4.7, 67);

        add("Lemongrass",
            List.of("lemongrass", "lemon grass", "sera"),
            "/images/spices/lemongrass.jpg",
            "Herbs & Leaves", 4.5, 78);

        add("Mace",
            List.of("mace", "wasawasi"),
            "/images/spices/mace.jpg",
            "Whole Spices", 4.8, 34);

        add("Turmeric",
            List.of("turmeric", "kaha", "haldi"),
            "/images/spices/turmeric.jpg",
            "Ground Spices", 4.5, 203);
    }

    private static void add(String canonical, List<String> aliases, String image,
                            String category, double rating, int reviewCount) {
        CATALOGUE.put(canonical, new SpiceDef(canonical, aliases, image, category, rating, reviewCount));
    }

    private static final String DEFAULT_IMAGE = "/images/spices/cinnamon.jpg";

    // ── CANONICALIZATION ──────────────────────────────────────────────────
    // Map any incoming spice name (from DB, URL, or form) to one of the 17
    // canonical names. Returns null if the name doesn't match any canonical
    // spice — such rows are excluded from the shop.
    public String canonicalize(String raw) {
        if (raw == null) return null;
        String lower = raw.trim().toLowerCase();
        if (lower.isEmpty()) return null;

        // Exact canonical match first (fast path)
        for (String canon : CATALOGUE.keySet()) {
            if (canon.equalsIgnoreCase(raw)) return canon;
        }
        // Then alias contains() match
        for (SpiceDef def : CATALOGUE.values()) {
            for (String alias : def.aliases()) {
                if (lower.contains(alias)) return def.canonical();
            }
        }
        return null;
    }

    private SpiceDef defFor(String canonical) {
        return canonical == null ? null : CATALOGUE.get(canonical);
    }

    // ── IMAGE RESOLUTION ──────────────────────────────────────────────────
    // Priority: 1) farmer-uploaded photo, 2) canonical stock image, 3) default.
    private String resolveImage(String canonical, List<ProductSubmission> subs) {
        if (subs != null) {
            for (ProductSubmission s : subs) {
                String url = s.getProductImageUrl();
                if (url != null && !url.isBlank()) return url;
            }
        }
        SpiceDef def = defFor(canonical);
        return def != null ? def.image() : DEFAULT_IMAGE;
    }

    // ── SHOP GRID: one card per canonical spice ──────────────────────────
    public List<Map<String, Object>> getShopGrid(String category) {
        // Bucket every approved submission by its canonical spice name
        List<ProductSubmission> approved =
                submissionRepo.findByStatusOrderByPricePerKgAsc(ProductSubmission.Status.APPROVED);

        Map<String, List<ProductSubmission>> buckets = new LinkedHashMap<>();
        for (String canon : CATALOGUE.keySet()) buckets.put(canon, new ArrayList<>());

        for (ProductSubmission s : approved) {
            String canon = canonicalize(s.getSpiceName());
            if (canon != null) buckets.get(canon).add(s);
        }

        List<Map<String, Object>> grid = new ArrayList<>();

        for (Map.Entry<String, List<ProductSubmission>> e : buckets.entrySet()) {
            List<ProductSubmission> subs = e.getValue();
            if (subs.isEmpty()) continue;

            SpiceDef def = CATALOGUE.get(e.getKey());

            // Category filter — prefer the category of real listings, fall back
            // to the canonical default so empty-category spices still behave.
            String spiceCategory = subs.get(0).getCategory();
            if (spiceCategory == null || spiceCategory.isBlank()) spiceCategory = def.defaultCategory();
            if (category != null && !category.isBlank()
                    && !"All".equalsIgnoreCase(category)
                    && !spiceCategory.equalsIgnoreCase(category)) continue;

            BigDecimal minPrice = subs.get(0).getPricePerKg();
            BigDecimal maxPrice = subs.get(subs.size() - 1).getPricePerKg();

            Map<String, Object> card = new LinkedHashMap<>();
            card.put("spiceName",    def.canonical());
            card.put("category",     spiceCategory);
            card.put("sellerCount",  subs.size());
            card.put("minPrice",     minPrice);
            card.put("maxPrice",     maxPrice);
            card.put("imageUrl",     resolveImage(def.canonical(), subs));
            card.put("rating",       def.rating());
            card.put("reviewCount",  def.reviewCount());
            grid.add(card);
        }
        return grid;
    }

    // ── PRODUCT DETAIL: all farmer listings for one canonical spice ──────
    public List<ProductSubmission> getListingsForSpice(String spiceName) {
        String canon = canonicalize(spiceName);
        if (canon == null) return List.of();

        SpiceDef def = CATALOGUE.get(canon);

        return submissionRepo
                .findByStatusOrderByPricePerKgAsc(ProductSubmission.Status.APPROVED)
                .stream()
                .filter(s -> canon.equals(canonicalize(s.getSpiceName())))
                .toList();
    }

    public String getImageForSpice(String spiceName) {
        String canon = canonicalize(spiceName);
        return resolveImage(canon, getListingsForSpice(spiceName));
    }

    public String getCanonicalName(String spiceName) {
        String canon = canonicalize(spiceName);
        return canon != null ? canon : spiceName;
    }

    public double getRatingForSpice(String spiceName) {
        SpiceDef def = defFor(canonicalize(spiceName));
        return def != null ? def.rating() : 4.3;
    }

    public int getReviewCountForSpice(String spiceName) {
        SpiceDef def = defFor(canonicalize(spiceName));
        return def != null ? def.reviewCount() : 50;
    }

    public List<String> getCategories() {
        return List.of("All", "Whole Spices", "Ground Spices", "Seeds", "Roots & Barks", "Herbs & Leaves");
    }

    public List<String> getAllowedSpiceNames() {
        return new ArrayList<>(CATALOGUE.keySet());
    }
}

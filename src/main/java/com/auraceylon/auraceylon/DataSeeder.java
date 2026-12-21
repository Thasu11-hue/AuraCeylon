package com.auraceylon.auraceylon;

import com.auraceylon.auraceylon.entity.*;
import com.auraceylon.auraceylon.repository.*;
import com.auraceylon.auraceylon.service.FarmerQRService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One-shot seed that runs only on an empty database.
 * Populates users, farmer profiles, product submissions, batches (sachets + stock + QR + published),
 * and a couple of bulk buyer requests so every feature has something to demo.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final ProductRepository productRepository;
    private final ProductSubmissionRepository submissionRepository;
    private final BatchRepository batchRepository;
    private final BulkOrderRepository bulkOrderRepository;
    private final ProductComplaintRepository complaintRepository;
    private final ProductReviewRepository reviewRepository;
    private final RecallNoticeRepository recallRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final FarmerQRService farmerQRService;

    public DataSeeder(UserRepository userRepository,
                      FarmerProfileRepository farmerProfileRepository,
                      ProductRepository productRepository,
                      ProductSubmissionRepository submissionRepository,
                      BatchRepository batchRepository,
                      BulkOrderRepository bulkOrderRepository,
                      ProductComplaintRepository complaintRepository,
                      ProductReviewRepository reviewRepository,
                      RecallNoticeRepository recallRepository,
                      NotificationRepository notificationRepository,
                      PasswordEncoder passwordEncoder,
                      FarmerQRService farmerQRService) {
        this.userRepository = userRepository;
        this.farmerProfileRepository = farmerProfileRepository;
        this.productRepository = productRepository;
        this.submissionRepository = submissionRepository;
        this.batchRepository = batchRepository;
        this.bulkOrderRepository = bulkOrderRepository;
        this.complaintRepository = complaintRepository;
        this.reviewRepository = reviewRepository;
        this.recallRepository = recallRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
        this.farmerQRService = farmerQRService;
    }

    @Override
    public void run(String... args) {
        // ── MIGRATION (runs every startup) ──
        // Older seeds stamped submissions with remote Unsplash URLs that are
        // now unreliable. Null them out so ShopService falls through to our
        // stable local images under /images/spices/*. Real farmer uploads
        // (which start with "/uploads/") are preserved as-is.
        healStaleProductImageUrls();

        // ── MIGRATION (runs every startup) ──
        // Batch.Status was added as part of the traceability hardening work.
        // Existing rows from older deployments are nullable — back-fill them
        // from remaining sachet stock so dashboards show a coherent badge.
        healMissingBatchStatus();

        // Idempotent guard: only seed brand-new rows if the database is empty.
        if (userRepository.count() > 0) return;

        // ── 1. ADMIN ──
        createUser("System Admin", "admin@auraceylon.com", "admin123", User.Role.ADMIN);

        // ── 2. FARMERS ──
        User f1 = createFarmer("Karunasena Dissanayake", "karunasena@farm.lk", "Matale",        "Bandara Spice Gardens",    2008, "3.5 acres", "Cinnamon, Pepper, Ginger");
        User f2 = createFarmer("Hemali Bandara",          "hemali@farm.lk",     "Kandy",         "Hemali Organics",          2012, "2.0 acres", "Cardamom, Pepper");
        User f3 = createFarmer("Sunil Rajapaksa",         "sunil@farm.lk",      "Galle",         "Rajapaksa Estate",         1987, "5.0 acres", "Cinnamon, Cloves");
        User f4 = createFarmer("Priya Wickramasinghe",    "priya@farm.lk",      "Kurunegala",    "Priya Spice Farms",        2015, "1.5 acres", "Turmeric, Chilli");
        User f5 = createFarmer("Roshan Perera",           "roshan@farm.lk",     "Nuwara Eliya",  "Highland Spices",          2010, "4.0 acres", "Cardamom, Nutmeg");
        User f6 = createFarmer("Anoma Jayawardena",       "anoma@farm.lk",      "Ratnapura",     "Anoma Family Groves",      2005, "2.8 acres", "Cinnamon, Cloves, Fennel");
        User f7 = createFarmer("Nimal Gunawardena",       "nimal@farm.lk",      "Kurunegala",    "Nimal Farms",              2018, "1.2 acres", "Chilli, Fenugreek");

        // Mark some farmers as verified for demo
        markVerified(f1);
        markVerified(f3);
        markVerified(f5);

        // ── 3. CUSTOMERS ──
        User c1 = createUser("Kamal Perera",   "kamal@gmail.com",  "pass123", User.Role.CUSTOMER);
        User c2 = createUser("Amara Fernando", "amara@gmail.com",  "pass123", User.Role.CUSTOMER);
        User c3 = createUser("Saman Silva",    "saman@gmail.com",  "pass123", User.Role.CUSTOMER);

        // ── 4. BULK BUYERS ──
        User b1 = createUser("Global Spice Co.",   "buyer@globalspice.com", "pass123", User.Role.BULK_BUYER);
        User b2 = createUser("Ceylon Exports Ltd", "buyer@ceylonexp.com",   "pass123", User.Role.BULK_BUYER);

        // ── 5. PRODUCT CATALOGUE (for admin products page) ──
        createProduct("Black Pepper", "Whole Spices",   1500.00, 420.0, "https://images.unsplash.com/photo-1599909631380-6c45c35afd67?w=600&auto=format&fit=crop");
        createProduct("Cinnamon",     "Whole Spices",   1650.00, 380.0, "https://images.unsplash.com/photo-1587131782738-de30ea91a542?w=600&auto=format&fit=crop");
        createProduct("Cardamom",     "Whole Spices",   4800.00, 95.0,  "https://images.unsplash.com/photo-1583174813110-c9f0c37e0d75?w=600&auto=format&fit=crop");
        createProduct("Cloves",       "Whole Spices",   2200.00, 140.0, "https://images.unsplash.com/photo-1506368083636-6defb67639a7?w=600&auto=format&fit=crop");
        createProduct("Turmeric",     "Ground Spices",  980.00,  290.0, "https://images.unsplash.com/photo-1615485290382-441e4d049cb5?w=600&auto=format&fit=crop");
        createProduct("Chilli",       "Ground Spices",  1200.00, 230.0, "https://images.unsplash.com/photo-1601482626053-5e25b9b5e2c2?w=600&auto=format&fit=crop");
        createProduct("Coriander",    "Ground Spices",  680.00,  310.0, "https://images.unsplash.com/photo-1617634903551-3c0e9dce3a6e?w=600&auto=format&fit=crop");
        createProduct("Cumin",        "Ground Spices",  950.00,  275.0, "https://images.unsplash.com/photo-1613759612065-d5a68572c0f8?w=600&auto=format&fit=crop");
        createProduct("Fennel",       "Seeds",          720.00,  160.0, "https://images.unsplash.com/photo-1506368083636-6defb67639a7?w=600&auto=format&fit=crop");
        createProduct("Fenugreek",    "Seeds",          540.00,  200.0, "https://images.unsplash.com/photo-1617634903551-3c0e9dce3a6e?w=600&auto=format&fit=crop");
        createProduct("Mustard",      "Seeds",          490.00,  250.0, "https://images.unsplash.com/photo-1613759612065-d5a68572c0f8?w=600&auto=format&fit=crop");
        createProduct("Ginger",       "Roots & Barks",  750.00,  195.0, "https://images.unsplash.com/photo-1615485500704-8e3b5e4d8c9d?w=600&auto=format&fit=crop");
        createProduct("Nutmeg",       "Roots & Barks",  3200.00, 85.0,  "https://images.unsplash.com/photo-1599909631380-6c45c35afd67?w=600&auto=format&fit=crop");
        createProduct("Mace",         "Whole Spices",   3800.00, 60.0,  "https://images.unsplash.com/photo-1506368083636-6defb67639a7?w=600&auto=format&fit=crop");
        createProduct("Lemongrass",   "Herbs & Leaves", 420.00,  120.0, "https://images.unsplash.com/photo-1587131782738-de30ea91a542?w=600&auto=format&fit=crop");
        createProduct("Curry Leaves", "Herbs & Leaves", 380.00,  90.0,  "https://images.unsplash.com/photo-1617634903551-3c0e9dce3a6e?w=600&auto=format&fit=crop");
        createProduct("Pandan Leaves","Herbs & Leaves", 320.00,  75.0,  "https://images.unsplash.com/photo-1587131782738-de30ea91a542?w=600&auto=format&fit=crop");

        // ── 6. APPROVED PRODUCT SUBMISSIONS (powers the shop page) ──
        // BLACK PEPPER — 5 farmers
        ProductSubmission ps1 = createSubmission(f1, "Black Pepper", "Whole Spices",
                "Sun-dried Tellicherry-grade black pepper from the highland gardens of Matale. Bold, pungent aroma with complex earthy undertones. Grown without synthetic pesticides using traditional Sri Lankan methods passed down three generations.",
                85.0, 1280.00, LocalDate.of(2025, 11, 10), "Matale");
        ProductSubmission ps2 = createSubmission(f2, "Black Pepper", "Whole Spices",
                "Premium black pepper from Kandy's misty highlands. Hand-picked at peak ripeness for maximum piperine content. Naturally dried over 14 days for intense flavour concentration.",
                60.0, 1350.00, LocalDate.of(2025, 11, 18), "Kandy");
        ProductSubmission ps3 = createSubmission(f3, "Black Pepper", "Whole Spices",
                "Coastal black pepper with a distinctly floral finish — influenced by the sea breeze of southern Galle. Certified organic. Sourced from a 3-acre estate maintained by the Rajapaksa family since 1987.",
                45.0, 1420.00, LocalDate.of(2025, 12, 2), "Galle");
        ProductSubmission ps4 = createSubmission(f4, "Black Pepper", "Whole Spices",
                "Kurunegala estate pepper. Medium heat, well-rounded flavour profile. Ideal for everyday cooking and grinding. Grown in fertile red-earth soil giving it a distinctive richness.",
                70.0, 1220.00, LocalDate.of(2025, 11, 25), "Kurunegala");
        ProductSubmission ps5 = createSubmission(f5, "Black Pepper", "Whole Spices",
                "Nuwara Eliya highland pepper from 1,800m elevation. Cool climate cultivation produces smaller, denser berries with exceptional heat and aroma — a rare terroir-driven spice.",
                40.0, 1520.00, LocalDate.of(2025, 12, 5), "Nuwara Eliya");

        // CINNAMON — 4 farmers
        ProductSubmission ps6 = createSubmission(f1, "Cinnamon", "Whole Spices",
                "True Ceylon Cinnamon (Cinnamomum verum) — the world's finest. Paper-thin quills hand-rolled by skilled craftsmen in Matale. Delicately sweet with floral and citrus notes. Export-grade quality.",
                120.0, 1400.00, LocalDate.of(2025, 10, 15), "Matale");
        ProductSubmission ps7 = createSubmission(f6, "Cinnamon", "Whole Spices",
                "Anoma's family cinnamon grove in Ratnapura produces bark of exceptional sweetness. Hand-peeled and air-dried in shade for 5 days. Low coumarin content. Perfect for desserts and chai.",
                90.0, 1480.00, LocalDate.of(2025, 10, 20), "Ratnapura");
        ProductSubmission ps8 = createSubmission(f3, "Cinnamon", "Whole Spices",
                "Southern coastal cinnamon from Galle's centuries-old spice gardens. Naturally processed, the quills form tight rolls with a complex warm-spice aroma. Popular with European export buyers.",
                75.0, 1550.00, LocalDate.of(2025, 11, 1), "Galle");
        createSubmission(f7, "Cinnamon", "Whole Spices",
                "Budget-friendly cinnamon from Kurunegala. Thicker bark, slightly more robust and spicy than highland varieties. Great for cooking curries and rice dishes. High oil content.",
                150.0, 1250.00, LocalDate.of(2025, 10, 28), "Kurunegala");

        // TURMERIC — 3 farmers
        ProductSubmission ps10 = createSubmission(f2, "Turmeric", "Ground Spices",
                "Deep golden Kandy turmeric with 4.2% curcumin content — among the highest recorded in Sri Lanka. Stone-ground at low temperature to preserve volatile oils. Intense colour and earthy-bitter aroma.",
                100.0, 850.00, LocalDate.of(2025, 9, 20), "Kandy");
        ProductSubmission ps11 = createSubmission(f4, "Turmeric", "Ground Spices",
                "Kurunegala turmeric, freshly dried and milled. Vibrant orange-yellow powder with a warm, slightly musky flavour. Ideal for curries, golden milk, and natural dyeing. No additives.",
                80.0, 780.00, LocalDate.of(2025, 9, 28), "Kurunegala");
        createSubmission(f6, "Turmeric", "Ground Spices",
                "Ratnapura red-soil turmeric. Distinctive deep amber hue. Traditionally used in Ayurvedic preparations. Grown without chemical fertilisers, certified by the Department of Agriculture Sri Lanka.",
                60.0, 920.00, LocalDate.of(2025, 10, 5), "Ratnapura");

        // CARDAMOM — 3 farmers
        ProductSubmission ps13 = createSubmission(f5, "Cardamom", "Whole Spices",
                "Nuwara Eliya green cardamom — the crown jewel of Ceylon spices. Cool highland climate produces pods with exceptionally high volatile oil content. Intensely aromatic, floral, and eucalyptus-tinged.",
                25.0, 4200.00, LocalDate.of(2025, 11, 15), "Nuwara Eliya");
        ProductSubmission ps14 = createSubmission(f2, "Cardamom", "Whole Spices",
                "Kandy estate cardamom. Large bold pods with a sweet, spicy aroma balanced with subtle mint notes. Sun-dried to preserve the natural green colour. Prized by tea blenders and pastry chefs.",
                20.0, 4500.00, LocalDate.of(2025, 11, 20), "Kandy");
        createSubmission(f1, "Cardamom", "Whole Spices",
                "Matale cardamom from mixed-shade gardens. Medium-sized pods, consistent quality, great for everyday use. Slightly more affordable than highland varieties without sacrificing flavour integrity.",
                30.0, 3900.00, LocalDate.of(2025, 11, 8), "Matale");

        // CHILLI — 3 farmers
        ProductSubmission ps16 = createSubmission(f3, "Chilli", "Ground Spices",
                "Galle red chilli — air-dried and stone-ground. Medium-high heat (SHU 35,000–45,000). Rich red colour from high capsanthin content. Fruity undertone beneath the heat.",
                65.0, 1050.00, LocalDate.of(2025, 10, 12), "Galle");
        ProductSubmission ps17 = createSubmission(f7, "Chilli", "Ground Spices",
                "Nimal's extra-hot highland chilli. High capsaicin — not for the faint-hearted. Deep brick-red colour. Dried slowly over 3 weeks for full flavour development.",
                50.0, 1150.00, LocalDate.of(2025, 10, 18), "Kurunegala");
        createSubmission(f4, "Chilli", "Ground Spices",
                "Mild Kurunegala chilli — perfect for families who want flavour without overwhelming heat. Bright red, sweet pepper forward. Great for dry rubs, marinades and soups.",
                80.0, 950.00, LocalDate.of(2025, 10, 22), "Kurunegala");

        // CLOVES — 2 farmers
        ProductSubmission ps19 = createSubmission(f3, "Cloves", "Whole Spices",
                "Galle whole cloves with exceptional eugenol content — 18% oil yield on steam distillation. Plump, heavy buds that sink in water. Intensely aromatic with warm, medicinal character.",
                35.0, 1950.00, LocalDate.of(2025, 11, 5), "Galle");
        createSubmission(f6, "Cloves", "Whole Spices",
                "Ratnapura cloves from a 50-year-old grove. Hand-harvested when buds are fully formed. Slightly sweeter profile than southern varieties.",
                28.0, 2100.00, LocalDate.of(2025, 11, 12), "Ratnapura");

        // GINGER — 2 farmers
        createSubmission(f7, "Ginger", "Roots & Barks",
                "Kurunegala dried ginger — sharp, peppery heat with clean finish. Sliced and sun-dried at source. High gingerol content. Excellent for ginger tea, curries and Ayurvedic preparations.",
                55.0, 650.00, LocalDate.of(2025, 10, 30), "Kurunegala");
        createSubmission(f1, "Ginger", "Roots & Barks",
                "Matale young ginger — milder and more aromatic than mature root. Thin-skinned, pale gold flesh. Ideal for pickling, fresh juicing and light curry pastes.",
                40.0, 720.00, LocalDate.of(2025, 11, 3), "Matale");

        // CORIANDER — 2 farmers
        createSubmission(f5, "Coriander", "Ground Spices",
                "Nuwara Eliya coriander seeds — grown at altitude for superior essential oil content. Citrusy, floral fragrance. Lightly roasted before grinding for enhanced depth.",
                70.0, 590.00, LocalDate.of(2025, 10, 8), "Nuwara Eliya");
        createSubmission(f2, "Coriander", "Ground Spices",
                "Kandy coriander. Rich, warm, slightly nutty undertone. Whole seeds slow-roasted over charcoal — an ancient technique that produces a smoky, complex powder.",
                90.0, 620.00, LocalDate.of(2025, 10, 14), "Kandy");

        // SINGLE FARMERS FOR REMAINING SPICES
        createSubmission(f4, "Cumin",        "Ground Spices",  "Kurunegala black cumin. Dense, earthy aroma with a warm, slightly bitter finish. Stone-ground fresh to order. High essential oil content.", 50.0, 820.00, LocalDate.of(2025, 10, 5), "Kurunegala");
        createSubmission(f6, "Fennel",       "Seeds",          "Ratnapura fennel seeds — pale green, plump, and intensely anise-scented. Used in Sri Lankan curry powders and as a digestive aid.", 45.0, 640.00, LocalDate.of(2025, 9, 25), "Ratnapura");
        createSubmission(f7, "Fenugreek",    "Seeds",          "Kurunegala fenugreek with characteristic bitter, maple-like flavour. Essential in Sri Lankan fish curries and pickles. Dried naturally.", 60.0, 460.00, LocalDate.of(2025, 9, 18), "Kurunegala");
        createSubmission(f1, "Mustard",      "Seeds",          "Matale black mustard seeds. Pungent, earthy, with a sharp bite when crushed. Used for tempering in coconut oil — a staple Sri Lankan technique.", 75.0, 420.00, LocalDate.of(2025, 9, 12), "Matale");
        createSubmission(f5, "Nutmeg",       "Roots & Barks",  "Nuwara Eliya whole nutmeg — large, perfectly formed kernels with a warm, sweet-spicy aroma. Exceptional for freshly grating over desserts.", 18.0, 2800.00, LocalDate.of(2025, 11, 22), "Nuwara Eliya");
        createSubmission(f3, "Mace",         "Whole Spices",   "Galle mace — the crimson lace that wraps the nutmeg seed. Floral, warm and faintly sweet. Dried to deep orange-red. Best ground fresh.", 12.0, 3400.00, LocalDate.of(2025, 11, 22), "Galle");
        createSubmission(f2, "Lemongrass",   "Herbs & Leaves", "Kandy lemongrass — vibrant citrus aroma with a clean, grassy finish. Dried and cut into 5cm sections. Ideal for broths, curries and herbal teas.", 30.0, 360.00, LocalDate.of(2025, 12, 1), "Kandy");
        createSubmission(f6, "Curry Leaves", "Herbs & Leaves", "Ratnapura fresh-dried curry leaves — the aromatic heart of Sri Lankan cooking. Sun-dried within hours of harvest to preserve volatile oils.", 20.0, 320.00, LocalDate.of(2025, 12, 3), "Ratnapura");
        createSubmission(f4, "Pandan Leaves","Herbs & Leaves", "Kurunegala pandan (rampe) — dried at low temperature to retain the distinctive sweet, floral aroma. Used in rice, desserts and curries.", 15.0, 280.00, LocalDate.of(2025, 12, 6), "Kurunegala");

        // ── 7. BATCHES (published, sachet stock + prices, so shop/checkout actually works) ──
        seedBatch(ps1,  "BATCH-2026-001", 1500.00, 8500.00, 3200.00, "Passed ISO 22000 — moisture 11.2%, piperine 6.8%");
        seedBatch(ps2,  "BATCH-2026-002", 1600.00, 7200.00, 2800.00, "Passed — piperine 7.1%, moisture 10.9%");
        seedBatch(ps3,  "BATCH-2026-003", 1750.00, 6000.00, 2500.00, "Passed organic certification — piperine 7.4%");
        seedBatch(ps4,  "BATCH-2026-004", 1450.00, 9000.00, 3500.00, "Passed — standard quality, moisture 12.1%");
        seedBatch(ps5,  "BATCH-2026-005", 1850.00, 5500.00, 2200.00, "Passed premium highland grade — piperine 8.1%");
        seedBatch(ps6,  "BATCH-2026-006", 1650.00,10000.00, 4000.00, "Passed Ceylon true cinnamon certification");
        seedBatch(ps7,  "BATCH-2026-007", 1750.00, 8000.00, 3200.00, "Passed — low coumarin verified");
        seedBatch(ps8,  "BATCH-2026-008", 1850.00, 7000.00, 2800.00, "Passed — export grade");
        seedBatch(ps10, "BATCH-2026-009",  980.00, 6000.00, 2400.00, "Passed — curcumin 4.2% verified");
        seedBatch(ps11, "BATCH-2026-010",  900.00, 5000.00, 2000.00, "Passed standard");
        seedBatch(ps13, "BATCH-2026-011", 4800.00, 3500.00, 1500.00, "Passed premium — volatile oil 8.2%");
        seedBatch(ps14, "BATCH-2026-012", 5200.00, 3000.00, 1200.00, "Passed — volatile oil 8.9%");
        seedBatch(ps16, "BATCH-2026-013", 1200.00, 5000.00, 2000.00, "Passed — SHU 38,000 verified");
        seedBatch(ps17, "BATCH-2026-014", 1350.00, 4500.00, 1800.00, "Passed — SHU 52,000 extra hot");
        seedBatch(ps19, "BATCH-2026-015", 2400.00, 4000.00, 1600.00, "Passed — eugenol 18% verified");

        // ── 8. BULK ORDER REQUESTS (demo for admin dashboard + B2B portal) ──
        seedBulkOrder(b1, "Cinnamon",   500, 1300.00, "Matale",  "Global Spice Co.",
                "+94 11 2345678", "No. 45, Export Processing Zone, Colombo 01",
                "Need export-grade whole quills, 5-month contract.", BulkOrder.Status.PENDING, null, null);
        seedBulkOrder(b1, "Black Pepper", 300, 1250.00, "Galle",  "Global Spice Co.",
                "+94 11 2345678", "No. 45, Export Processing Zone, Colombo 01",
                "Must be certified organic.", BulkOrder.Status.APPROVED,
                "Verified availability with farmer Sunil Rajapaksa. Delivery in 3 weeks.",
                new BigDecimal("1300.00"));
        seedBulkOrder(b2, "Cardamom",   150, 4000.00, "Nuwara Eliya", "Ceylon Exports Ltd",
                "+94 81 2233445", "123 Export House, Peradeniya Road, Kandy",
                "For premium EU buyer — need lab certificate.", BulkOrder.Status.PENDING, null, null);

        // ── 9. REVIEWS (gives the product-detail page a warm look on first load) ──
        seedReview(c1, ps6, 5, "The aroma is incredible — you can smell it the moment you open the pack. Real Ceylon cinnamon, unmistakable.");
        seedReview(c2, ps6, 4, "Beautiful thin quills, genuinely sweet. Packaging could be sturdier for courier delivery.");
        seedReview(c1, ps1, 5, "Piperine kick is very real. Grinds into a fragrant powder — best pepper I've bought online.");
        seedReview(c3, ps13, 5, "Nuwara Eliya cardamom is next level — floral and clean. Will buy again.");
        seedReview(c2, ps10, 4, "Turmeric colour and flavour are great. Arrived fresh and well-sealed.");
        seedReview(c3, ps19, 5, "Plump, oily cloves — a little goes a long way in curries.");

        // ── 10. COMPLAINTS (demo for admin triage queue) ──
        seedComplaint(c1, batchRepository.findByBatchCode("BATCH-2026-004").orElse(null),
                ProductComplaint.Type.PACKAGING,
                "The outer box arrived dented and one 250g sachet had torn at the seam. The pepper itself was fine, but the presentation was poor.",
                ProductComplaint.Status.IN_REVIEW,
                "Thank you for reporting this — we've escalated to our packaging partner and are couriering a replacement sachet to you free of charge.");

        seedComplaint(c2, batchRepository.findByBatchCode("BATCH-2026-014").orElse(null),
                ProductComplaint.Type.POOR_QUALITY,
                "The heat level seems lower than advertised — I expected much more kick from the chilli powder.",
                ProductComplaint.Status.PENDING, null);

        seedComplaint(c3, batchRepository.findByBatchCode("BATCH-2026-010").orElse(null),
                ProductComplaint.Type.BAD_SMELL,
                "The turmeric has a slightly off, musty smell. The colour looks right but the aroma isn't as warm as Aura Ceylon samples I've tried before.",
                ProductComplaint.Status.RESOLVED,
                "We sampled the same batch and agree the aroma was below our standard. A full refund has been credited back to your card, and the remaining batch has been pulled from the shop.");

        // ── 11. RECALL / ISSUE NOTICE (shown as a banner on the batch trace page) ──
        User adminUser = userRepository.findByEmail("admin@auraceylon.com").orElse(null);
        batchRepository.findByBatchCode("BATCH-2026-010").ifPresent(b -> {
            RecallNotice r = new RecallNotice();
            r.setBatch(b);
            r.setSeverity(RecallNotice.Severity.WARNING);
            r.setTitle("Aroma below quality benchmark — partial recall");
            r.setMessage("A small number of 250g packs from this turmeric batch showed reduced aroma on our re-test. "
                    + "If your pack feels musty, contact support for a full refund. The batch has been withdrawn from the shop.");
            r.setActive(true);
            r.setCreatedBy(adminUser);
            recallRepository.save(r);
        });

        // ── 12. NOTIFICATIONS (so every role's inbox has something on first boot) ──
        seedNotification(f1, Notification.Type.SUCCESS,
                "Farmer profile approved",
                "Your farmer profile has been approved. You can now submit products for listing.",
                "/farmer/dashboard");
        seedNotification(f1, Notification.Type.SUCCESS,
                "Product approved: Cinnamon",
                "Your Cinnamon submission is live in the shop. A traceable batch with QR code has been generated.",
                "/farmer/dashboard");
        seedNotification(f2, Notification.Type.INFO,
                "Welcome to Aura Ceylon",
                "Thanks for joining the platform — submit your first product from the dashboard to get started.",
                "/farmer/dashboard");

        seedNotification(c1, Notification.Type.INFO,
                "Order #1 — Confirmed",
                "Your order has been confirmed and is being prepared for dispatch.",
                "/customer/orders");
        seedNotification(c3, Notification.Type.SUCCESS,
                "Complaint resolved",
                "Your complaint about turmeric aroma has been resolved. A full refund has been credited.",
                "/customer/complaints");

        seedNotification(b1, Notification.Type.SUCCESS,
                "Bulk request approved: Black Pepper",
                "Quoted price: LKR 8500/kg. Our admin has scheduled a call to finalise the contract.",
                "/b2b/my-requests");

        if (adminUser != null) {
            seedNotification(adminUser, Notification.Type.WARNING,
                    "Active quality notice",
                    "A WARNING-level recall is currently active on BATCH-2026-010 (Turmeric).",
                    "/admin/recalls");
        }

        System.out.println("✅ DataSeeder: Demo data loaded successfully!");
        System.out.println("   Admin:       admin@auraceylon.com        / admin123");
        System.out.println("   Farmer:      karunasena@farm.lk          / farmer123");
        System.out.println("   Customer:    kamal@gmail.com             / pass123");
        System.out.println("   Bulk buyer:  buyer@globalspice.com       / pass123");
        System.out.println("   Shop:        http://localhost:8080/shop");
    }

    // ────────────────────────────────────────────────────────────
    // Helpers
    // ────────────────────────────────────────────────────────────

    private User createUser(String name, String email, String password, User.Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(password));
        u.setRole(role);
        u.setIsActive(true);
        u.setIsVerified(false);
        return userRepository.save(u);
    }

    /** Create a FARMER user + approved FarmerProfile + QR + farmer code. */
    private User createFarmer(String name, String email, String region, String farmName,
                              int farmingSince, String farmSize, String speciality) {
        User u = createUser(name, email, "farmer123", User.Role.FARMER);

        // Generate farmer code + QR (so public /farmer/public/FAR-YYYY-NNN works immediately)
        farmerQRService.generateFarmerQR(u);

        // Pre-approved profile so they can submit products out of the box
        FarmerProfile p = new FarmerProfile();
        p.setUser(u);
        p.setPhone("+94 77 " + (1000000 + (int) (Math.random() * 8999999)));
        p.setRegion(region);
        p.setNic(generateNic());
        p.setFarmName(farmName);
        p.setFarmingSince(farmingSince);
        p.setFarmSizeAcres(farmSize);
        p.setSpecialitySpices(speciality);
        p.setBio(farmName + " has been cultivating premium Ceylon spices since " + farmingSince
                + " using traditional Sri Lankan practices combined with modern quality controls.");
        p.setIsApproved(true);
        farmerProfileRepository.save(p);

        return u;
    }

    private void markVerified(User farmer) {
        farmer.setIsVerified(true);
        userRepository.save(farmer);
    }

    private String generateNic() {
        // Simple mock NIC — 9 digits + 'V'
        return String.valueOf(600000000L + (long) (Math.random() * 399999999L)) + "V";
    }

    private void createProduct(String name, String category, double price, double stock, String imageUrl) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setPricePerKg(BigDecimal.valueOf(price));
        p.setStockKg(BigDecimal.valueOf(stock));
        p.setImageUrl(imageUrl);
        p.setIsActive(true);
        productRepository.save(p);
    }

    private ProductSubmission createSubmission(User farmer, String spiceName, String category,
                                               String description, double qty, double price,
                                               LocalDate harvestDate, String region) {
        ProductSubmission s = new ProductSubmission();
        s.setFarmer(farmer);
        s.setSpiceName(spiceName);
        s.setCategory(category);
        s.setDescription(description);
        s.setQuantityKg(BigDecimal.valueOf(qty));
        s.setPricePerKg(BigDecimal.valueOf(price));
        s.setHarvestDate(harvestDate);
        // Seeded spices get a realistic 24-month shelf life so the public
        // batch-trace page shows a proper "Best Before" date on first boot.
        s.setExpiryDate(harvestDate == null ? null : harvestDate.plusMonths(24));
        s.setRegion(region);
        s.setStatus(ProductSubmission.Status.APPROVED);
        s.setIsOutOfStock(false);
        // Leave productImageUrl null — ShopService will resolve it to the
        // canonical local image (/images/spices/<slug>.jpg) at render time.
        // When a farmer re-uploads via /farmer/product/{id}/update-image the
        // uploaded URL (starting with "/uploads/") becomes the source of truth.
        return submissionRepository.save(s);
    }

    /**
     * Drop any productImageUrl that isn't a real farmer upload. Farmer uploads
     * are stored under /uploads/ by {@code FarmerController#submitProduct}; any
     * other value (legacy Unsplash seeds, absolute http(s) links, blanks) is
     * cleared so the shop falls back to the canonical local image.
     */
    /**
     * Back-fill {@code Batch.status} for existing rows created before the
     * enum was introduced. Pure stock-derived logic — no network calls,
     * no audit trail, just "pretend the batch was just created and compute".
     */
    private void healMissingBatchStatus() {
        var all = batchRepository.findAll();
        int healed = 0;
        for (Batch b : all) {
            if (b.getStatus() != null) continue;
            int total = safe(b.getStock100g()) + safe(b.getStock250g()) + safe(b.getStock500g());
            b.setStatus(total == 0
                    ? Batch.Status.OUT_OF_STOCK
                    : (total <= 20 ? Batch.Status.LOW_STOCK : Batch.Status.AVAILABLE));
            batchRepository.save(b);
            healed++;
        }
        if (healed > 0) {
            System.out.println("🩹 DataSeeder: back-filled Batch.status on " + healed + " legacy row(s).");
        }
    }

    private static int safe(Integer n) { return n == null ? 0 : n; }

    private void healStaleProductImageUrls() {
        var all = submissionRepository.findAll();
        int healed = 0;
        for (ProductSubmission s : all) {
            String url = s.getProductImageUrl();
            if (url == null) continue;
            String trimmed = url.trim();
            boolean isRealUpload = trimmed.startsWith("/uploads/");
            boolean isLocalStock = trimmed.startsWith("/images/spices/");
            if (!isRealUpload && !isLocalStock) {
                s.setProductImageUrl(null);
                healed++;
            }
        }
        if (healed > 0) {
            submissionRepository.saveAll(all);
        }
    }


    /**
     * Seed a fully-populated batch: costs, commission, profit, sachet counts, sachet stock,
     * sachet prices, published=true so it shows up in the shop.
     * QR generation is skipped here — the TraceabilityBackfillRunner can fill those in on startup.
     */
    private void seedBatch(ProductSubmission sub, String code, double sellingPrice,
                           double processingCost, double packagingCost, String labResults) {
        BigDecimal qty        = sub.getQuantityKg();
        BigDecimal supplyVal  = sub.getPricePerKg().multiply(qty);
        BigDecimal commission = supplyVal.multiply(new BigDecimal("0.15")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal farmerPay  = supplyVal.subtract(commission);
        BigDecimal proc       = BigDecimal.valueOf(processingCost);
        BigDecimal pkg        = BigDecimal.valueOf(packagingCost);
        BigDecimal totalCost  = farmerPay.add(proc).add(pkg).setScale(2, RoundingMode.HALF_UP);
        BigDecimal sellingBD  = BigDecimal.valueOf(sellingPrice);
        BigDecimal revenue    = sellingBD.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal profit     = revenue.subtract(totalCost).setScale(2, RoundingMode.HALF_UP);

        // Sachet split: 40% x 100g, 40% x 250g, 20% x 500g
        long totalGrams = qty.multiply(new BigDecimal("1000")).longValue();
        long grams100   = totalGrams * 40 / 100;
        long grams250   = totalGrams * 40 / 100;
        long grams500   = totalGrams - grams100 - grams250;
        int count100g   = (int) (grams100 / 100);
        int count250g   = (int) (grams250 / 250);
        int count500g   = (int) (grams500 / 500);

        BigDecimal price100g = sellingBD.multiply(new BigDecimal("0.1"))
                                        .multiply(new BigDecimal("1.05"))
                                        .setScale(2, RoundingMode.HALF_UP);
        BigDecimal price250g = sellingBD.multiply(new BigDecimal("0.25"))
                                        .multiply(new BigDecimal("1.03"))
                                        .setScale(2, RoundingMode.HALF_UP);
        BigDecimal price500g = sellingBD.multiply(new BigDecimal("0.5"))
                                        .setScale(2, RoundingMode.HALF_UP);

        Batch b = new Batch();
        b.setBatchCode(code);
        b.setSubmission(sub);
        b.setQuantityKg(qty);
        b.setSellingPricePerKg(sellingBD);
        b.setProcessingCost(proc);
        b.setPackagingCost(pkg);
        b.setTotalCost(totalCost);
        b.setCommissionAmount(commission);
        b.setProfit(profit);
        b.setSachets100g(count100g);
        b.setSachets250g(count250g);
        b.setSachets500g(count500g);
        b.setStock100g(count100g);
        b.setStock250g(count250g);
        b.setStock500g(count500g);
        b.setPrice100g(price100g);
        b.setPrice250g(price250g);
        b.setPrice500g(price500g);
        b.setLabResults(labResults);
        b.setIsPublished(true);
        b.setCreatedAt(LocalDateTime.now());
        batchRepository.save(b);
    }

    private void seedBulkOrder(User buyer, String product, int qty, double targetPrice,
                               String region, String company, String phone, String address,
                               String notes, BulkOrder.Status status,
                               String adminResponse, BigDecimal quotedPrice) {
        BulkOrder r = new BulkOrder();
        r.setBuyer(buyer);
        r.setProductInterest(product);
        r.setQuantityRequired(qty);
        r.setTargetPricePerKg(BigDecimal.valueOf(targetPrice));
        r.setPreferredRegion(region);
        r.setCompanyName(company);
        r.setContactPhone(phone);
        r.setDeliveryAddress(address);
        r.setNotes(notes);
        r.setStatus(status);
        r.setAdminResponse(adminResponse);
        r.setQuotedPricePerKg(quotedPrice);
        if (status != BulkOrder.Status.PENDING) {
            r.setReviewedAt(LocalDateTime.now().minusDays(1));
        }
        bulkOrderRepository.save(r);
    }

    /** Demo seed: customer review tied to one farmer's submission of the spice. */
    private void seedReview(User customer, ProductSubmission submission,
                            int rating, String comment) {
        if (customer == null || submission == null) return;
        ProductReview r = new ProductReview();
        r.setCustomer(customer);
        r.setSubmission(submission);
        r.setRating(rating);
        r.setComment(comment);
        reviewRepository.save(r);
    }

    /** Demo seed: dispatch a notification into a user's inbox. */
    private void seedNotification(User user, Notification.Type type,
                                  String title, String message, String linkUrl) {
        if (user == null) return;
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setLinkUrl(linkUrl);
        n.setRead(false);
        notificationRepository.save(n);
    }

    /** Demo seed: customer quality complaint against a specific batch. */
    private void seedComplaint(User customer, Batch batch,
                               ProductComplaint.Type type, String description,
                               ProductComplaint.Status status, String adminResponse) {
        if (customer == null || batch == null) return;
        ProductComplaint c = new ProductComplaint();
        c.setCustomer(customer);
        c.setBatch(batch);
        c.setBatchCodeSnapshot(batch.getBatchCode());
        if (batch.getSubmission() != null) {
            c.setSubmission(batch.getSubmission());
            c.setProductNameSnapshot(batch.getSubmission().getSpiceName());
        }
        c.setComplaintType(type);
        c.setDescription(description);
        c.setStatus(status);
        c.setAdminResponse(adminResponse);
        complaintRepository.save(c);
    }
}

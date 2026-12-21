package com.auraceylon.auraceylon.service;

import com.auraceylon.auraceylon.dto.FarmerPaymentSummary;
import com.auraceylon.auraceylon.entity.*;
import com.auraceylon.auraceylon.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FarmerService {

    @Autowired private FarmerProfileRepository farmerProfileRepository;
    @Autowired private ProductSubmissionRepository productSubmissionRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private BatchService batchService;
    @Autowired private NotificationService notificationService;

    // ── FARMER PROFILE ──────────────────────────────────────────────────

    // Check if farmer has submitted their profile yet
    public boolean hasProfile(User user) {
        return farmerProfileRepository.existsByUser(user);
    }

    // Get farmer's full profile details
    public Optional<FarmerProfile> getProfile(User user) {
        return farmerProfileRepository.findByUser(user);
    }

    // ── Get farmer profile by its own ID (used by admin verify/revoke) ──
    public Optional<FarmerProfile> getProfileById(Long profileId) {
        return farmerProfileRepository.findById(profileId);
    }

    // Save or update a farmer profile
    public FarmerProfile saveProfile(FarmerProfile profile) {
        return farmerProfileRepository.save(profile);
    }

    // Check if admin has approved this farmer's profile
    public boolean isApproved(User user) {
        return farmerProfileRepository.findByUser(user)
                .map(FarmerProfile::getIsApproved)
                .orElse(false);
    }

    // ── ADMIN: ALL FARMERS ───────────────────────────────────────────────

    // Get all farmer profiles ordered by newest first
    public List<FarmerProfile> getAllFarmerProfiles() {
        return farmerProfileRepository.findAllByOrderByCreatedAtDesc();
    }

    // Get only farmers awaiting approval
    public List<FarmerProfile> getPendingFarmerProfiles() {
        return farmerProfileRepository.findByIsApprovedFalseOrderByCreatedAtDesc();
    }

    // Admin approves a farmer profile — they can now submit products
    public void approveFarmer(Long profileId) {
        farmerProfileRepository.findById(profileId).ifPresent(p -> {
            p.setIsApproved(true);
            farmerProfileRepository.save(p);
            notificationService.success(p.getUser(),
                    "Farmer profile approved",
                    "Your farmer profile has been approved by the Aura Ceylon team. "
                            + "You can now submit products for listing.",
                    "/farmer/dashboard");
        });
    }

    // Admin rejects a farmer profile
    public void rejectFarmer(Long profileId) {
        farmerProfileRepository.findById(profileId).ifPresent(p -> {
            p.setIsApproved(false);
            farmerProfileRepository.save(p);
            notificationService.warning(p.getUser(),
                    "Farmer profile not approved",
                    "Your farmer profile was not approved. Please review your details "
                            + "and resubmit, or contact admin support for guidance.",
                    "/farmer/dashboard");
        });
    }

    // ── PRODUCT SUBMISSIONS ──────────────────────────────────────────────

    // Save a new or updated product submission
    public ProductSubmission saveSubmission(ProductSubmission submission) {
        return productSubmissionRepository.save(submission);
    }

    // Get all submissions by a specific farmer (for their dashboard)
    public List<ProductSubmission> getSubmissionsByFarmer(User farmer) {
        return productSubmissionRepository.findByFarmerOrderByCreatedAtDesc(farmer);
    }

    // ── NEW: Get a single submission by ID (used for out-of-stock toggle) ──
    public Optional<ProductSubmission> getSubmissionById(Long id) {
        return productSubmissionRepository.findById(id);
    }

    // Get all submissions currently awaiting admin review
    public List<ProductSubmission> getPendingSubmissions() {
        return productSubmissionRepository.findByStatusOrderByCreatedAtDesc(
                ProductSubmission.Status.PENDING);
    }

    // Get all submissions regardless of status (for admin overview)
    public List<ProductSubmission> getAllSubmissions() {
        return productSubmissionRepository.findAllByOrderByCreatedAtDesc();
    }

    // ── ADMIN: APPROVE SUBMISSION → AUTO-CREATE BATCH + QR ──
    // When admin approves a farmer submission:
    //   1. Marks submission as APPROVED
    //   2. Auto-creates a Product entry in the catalogue
    //   3. Auto-creates a published Batch with a QR code for traceability
    //   4. Admin can override the farmer's requested price with a final selling price
    public void approveSubmission(Long submissionId, BigDecimal finalPrice) {
        productSubmissionRepository.findById(submissionId).ifPresent(sub -> {

            // ── Step 1: Mark submission as approved ──
            sub.setStatus(ProductSubmission.Status.APPROVED);
            productSubmissionRepository.save(sub);

            // ── Step 2: Use finalPrice if admin set one, otherwise use farmer's price ──
            BigDecimal sellingPrice = (finalPrice != null && finalPrice.compareTo(BigDecimal.ZERO) > 0)
                    ? finalPrice
                    : sub.getPricePerKg();

            // ── Step 3: Auto-create Product in system ──
            Product product = new Product();
            product.setName(sub.getSpiceName());
            product.setCategory(sub.getCategory());
            product.setDescription(sub.getDescription());
            product.setPricePerKg(sellingPrice);
            product.setStockKg(sub.getQuantityKg());
            product.setIsActive(true);
            productRepository.save(product);

            // ── Step 4: Auto-create Batch with QR code ──
            // Uses default processing cost of LKR 500 and packaging cost of LKR 300
            // Sachet split: 40% x 100g, 40% x 250g, 20% x 500g
            // Admin can adjust these later from /admin/batches if needed
            try {
                batchService.createBatch(
                        submissionId,
                        new BigDecimal("500.00"),   // default processing cost
                        new BigDecimal("300.00"),   // default packaging cost
                        sellingPrice,
                        40, 40, 20,                  // sachet split percentages
                        "Pending lab verification",
                        "Auto-created on admin approval"
                );
            } catch (Exception e) {
                // Batch creation failure should not block submission approval
                System.err.println("Warning: Auto batch creation failed for submission "
                        + submissionId + ": " + e.getMessage());
            }

            notificationService.success(sub.getFarmer(),
                    "Product approved: " + sub.getSpiceName(),
                    "Your " + sub.getSpiceName() + " submission has been approved and is now live in the shop. "
                            + "A traceable batch with a QR code has been created automatically.",
                    "/farmer/dashboard");
        });
    }

    // Admin rejects a submission with a reason the farmer can see
    public void rejectSubmission(Long submissionId, String notes) {
        productSubmissionRepository.findById(submissionId).ifPresent(sub -> {
            sub.setStatus(ProductSubmission.Status.REJECTED);
            // Store the reason so farmer knows what to fix and resubmit
            sub.setAdminNotes(notes);
            productSubmissionRepository.save(sub);

            String reason = (notes == null || notes.isBlank())
                    ? "Please review your submission and try again."
                    : notes;
            notificationService.warning(sub.getFarmer(),
                    "Product not approved: " + sub.getSpiceName(),
                    "Your " + sub.getSpiceName() + " submission was not approved. Reason: " + reason,
                    "/farmer/dashboard");
        });
    }

    // ── PAYMENT SUMMARIES (Admin view) ───────────────────────────────────
    // Groups all approved submissions by farmer and calculates what each is owed
    public List<FarmerPaymentSummary> getAllFarmerPaymentSummaries() {
        List<ProductSubmission> approved = productSubmissionRepository
                .findByStatusOrderByCreatedAtDesc(ProductSubmission.Status.APPROVED);

        // Group submissions by farmer ID
        Map<Long, List<ProductSubmission>> byFarmer = approved.stream()
                .collect(Collectors.groupingBy(s -> s.getFarmer().getId()));

        List<FarmerPaymentSummary> summaries = new ArrayList<>();
        for (Map.Entry<Long, List<ProductSubmission>> entry : byFarmer.entrySet()) {
            List<ProductSubmission> subs = entry.getValue();
            User farmer = subs.get(0).getFarmer();

            // Total supply value = sum of (price × quantity) for all approved submissions
            BigDecimal total = subs.stream()
                    .map(s -> {
                        BigDecimal p = s.getPricePerKg() != null ? s.getPricePerKg() : BigDecimal.ZERO;
                        BigDecimal q = s.getQuantityKg() != null ? s.getQuantityKg() : BigDecimal.ZERO;
                        return p.multiply(q);
                    })
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            String region = farmerProfileRepository.findByUser(farmer)
                    .map(FarmerProfile::getRegion).orElse("—");

            summaries.add(new FarmerPaymentSummary(
                    farmer.getId(), farmer.getFullName(), farmer.getEmail(),
                    region, subs.size(), total, false
            ));
        }
        return summaries;
    }

    // ── FARMER EARNINGS (Farmer's own view) ──────────────────────────────
    // Shows a single farmer their own earnings summary
    public FarmerPaymentSummary getFarmerEarnings(User farmer) {
        List<ProductSubmission> approved = productSubmissionRepository
                .findByStatusOrderByCreatedAtDesc(ProductSubmission.Status.APPROVED)
                .stream()
                .filter(s -> s.getFarmer().getId().equals(farmer.getId()))
                .collect(Collectors.toList());

        // Total supply value for this farmer
        BigDecimal total = approved.stream()
                .map(s -> {
                    BigDecimal p = s.getPricePerKg() != null ? s.getPricePerKg() : BigDecimal.ZERO;
                    BigDecimal q = s.getQuantityKg() != null ? s.getQuantityKg() : BigDecimal.ZERO;
                    return p.multiply(q);
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String region = farmerProfileRepository.findByUser(farmer)
                .map(FarmerProfile::getRegion).orElse("—");

        return new FarmerPaymentSummary(
                farmer.getId(), farmer.getFullName(), farmer.getEmail(),
                region, approved.size(), total, false
        );
    }
}
package com.fdaml.customerrisk.config;

import static com.fdaml.customerrisk.rules.FactorLevel.BASIC_ACCOUNT;
import static com.fdaml.customerrisk.rules.FactorLevel.BEHAVIOUR_CONSISTENT;
import static com.fdaml.customerrisk.rules.FactorLevel.BEHAVIOUR_MATERIAL_DEVIATION;
import static com.fdaml.customerrisk.rules.FactorLevel.BEHAVIOUR_MINOR_DEVIATION;
import static com.fdaml.customerrisk.rules.FactorLevel.CASH_INTENSIVE;
import static com.fdaml.customerrisk.rules.FactorLevel.COMPANY_COMPLEX;
import static com.fdaml.customerrisk.rules.FactorLevel.COMPANY_LAYERED;
import static com.fdaml.customerrisk.rules.FactorLevel.COMPANY_SIMPLE;
import static com.fdaml.customerrisk.rules.FactorLevel.CROSS_BORDER_PAYMENTS;
import static com.fdaml.customerrisk.rules.FactorLevel.DILIGENCE_CURRENT;
import static com.fdaml.customerrisk.rules.FactorLevel.DILIGENCE_INCOMPLETE;
import static com.fdaml.customerrisk.rules.FactorLevel.DILIGENCE_REVIEW_DUE;
import static com.fdaml.customerrisk.rules.FactorLevel.INDIVIDUAL;
import static com.fdaml.customerrisk.rules.FactorLevel.JURISDICTION_ELEVATED;
import static com.fdaml.customerrisk.rules.FactorLevel.JURISDICTION_HIGH;
import static com.fdaml.customerrisk.rules.FactorLevel.JURISDICTION_STANDARD;
import static com.fdaml.customerrisk.rules.FactorLevel.PAYMENTS_AND_CARDS;
import static com.fdaml.customerrisk.rules.FactorLevel.SCREENING_CLEAR;
import static com.fdaml.customerrisk.rules.FactorLevel.SCREENING_CONFIRMED;
import static com.fdaml.customerrisk.rules.FactorLevel.SCREENING_PENDING;
import static com.fdaml.customerrisk.rules.FactorLevel.SCREENING_RESOLVED;
import static com.fdaml.customerrisk.rules.FactorLevel.VOLUME_HIGH;
import static com.fdaml.customerrisk.rules.FactorLevel.VOLUME_HIGH_VARIED;
import static com.fdaml.customerrisk.rules.FactorLevel.VOLUME_LOW;
import static com.fdaml.customerrisk.rules.FactorLevel.VOLUME_MODERATE;

import com.fdaml.customerrisk.entity.CustomerProfile;
import com.fdaml.customerrisk.entity.CustomerType;
import com.fdaml.customerrisk.entity.DueDiligenceStatus;
import com.fdaml.customerrisk.entity.RiskAssessment;
import com.fdaml.customerrisk.repository.CustomerProfileRepository;
import com.fdaml.customerrisk.repository.RiskAssessmentRepository;
import com.fdaml.customerrisk.rules.FactorLevel;
import com.fdaml.customerrisk.rules.RiskMethodology;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds {@value #CUSTOMERS} fictional customers when {@code fdaml.demo.seed-customers=true}, adding any that are missing.
 * IDs start at CUS-10001 and cover every customer of tools/demo-data/generate_transactions.py. Scores are never typed in: every one
 * comes from {@link RiskMethodology}. The same customers and scores are produced each time; dates are relative to
 * today. CUS-10025 reproduces the case study's §5 sample (68, HIGH).
 */
@Component
@ConditionalOnProperty(prefix = "fdaml.demo", name = "seed-customers", havingValue = "true")
public class DemoCustomerSeeder implements ApplicationRunner {

    static final int CUSTOMERS = 500;
    static final int SAMPLE_CUSTOMER = 10025;
    private static final int FIRST_ID = 10001;
    private static final List<FactorLevel> SAMPLE_LEVELS = List.of(COMPANY_LAYERED, JURISDICTION_ELEVATED,
            CROSS_BORDER_PAYMENTS, VOLUME_HIGH, SCREENING_RESOLVED, BEHAVIOUR_MATERIAL_DEVIATION, DILIGENCE_REVIEW_DUE);
    private static final Logger log = LoggerFactory.getLogger(DemoCustomerSeeder.class);

    private static final String[] GIVEN = {"Avery", "Rowan", "Kiran", "Noor", "Sasha", "Devi", "Mika", "Tariq", "Lena",
            "Omar", "Priya", "Jonas"};
    private static final String[] FAMILY = {"Example", "Sample", "Testwell", "Demore", "Mockford", "Fictus", "Placeholder"};
    private static final String[] COMPANY = {"Bluefern", "Northquay", "Silverbirch", "Harbourline", "Copperleaf",
            "Lanternway", "Stonebridge", "Meadowlark", "Ironwood", "Saffron Gate"};
    private static final String[] COMPANY_SUFFIX = {"Trading (Demo)", "Logistics (Demo)", "Foods (Demo)"};
    private static final String[] OCCUPATIONS = {"Salaried employee", "Self-employed professional", "Retired",
            "Small-business owner"};
    private static final String[] SECTORS = {"Wholesale trade", "Transport and logistics", "Food and hospitality"};

    private final CustomerProfileRepository customers;
    private final RiskAssessmentRepository assessments;
    private final Clock clock;

    public DemoCustomerSeeder(CustomerProfileRepository customers, RiskAssessmentRepository assessments, Clock clock) {
        this.customers = customers;
        this.assessments = assessments;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (customers.count() >= CUSTOMERS) {
            return;
        }
        Random random = new Random(42);
        for (int i = 0; i < CUSTOMERS; i++) {
            seed(i, random);
        }
        log.info("Seeded demo customers up to {}", CUSTOMERS);
    }

    private void seed(int index, Random random) {
        int number = FIRST_ID + index;
        boolean sample = number == SAMPLE_CUSTOMER;
        boolean company = sample || random.nextInt(100) < 45;
        List<FactorLevel> levels = sample ? SAMPLE_LEVELS : randomLevels(company, random);

        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        CustomerProfile customer = customer(number, index, company, levels, LocalDate.ofInstant(now, ZoneOffset.UTC),
                now, random);
        List<RiskAssessment> history = new ArrayList<>();
        if (sample || index % 3 == 0) {
            // An earlier result from before today's concerns appeared, so the history shows a change.
            Instant earlier = now.minus(240, ChronoUnit.DAYS);
            history.add(assessment(number, 1, customer, withoutConcerns(levels), "Earlier scheduled assessment",
                    earlier));
        }
        history.add(assessment(number, history.size() + 1, customer, levels, "Scheduled reassessment", now));

        // Built even when it exists, because each customer uses up random numbers the next ones depend on.
        if (customers.findByCustomerId(customer.getCustomerId()).isPresent()) {
            return;
        }
        customers.save(customer);
        history.forEach(assessments::save);
    }

    private static RiskAssessment assessment(int number, int sequence, CustomerProfile customer,
                                             List<FactorLevel> levels, String rationale, Instant at) {
        return new RiskAssessment("RA-" + number + "-" + sequence, customer, RiskMethodology.V1_0.score(levels),
                rationale, "SYSTEM", at);
    }

    private static CustomerProfile customer(int number, int index, boolean company, List<FactorLevel> levels,
                                            LocalDate today, Instant now, Random random) {
        String name = company
                ? COMPANY[index % COMPANY.length] + " " + COMPANY_SUFFIX[index / COMPANY.length % COMPANY_SUFFIX.length]
                : GIVEN[index % GIVEN.length] + " " + FAMILY[index % FAMILY.length];
        if (index >= (company ? COMPANY.length * COMPANY_SUFFIX.length : GIVEN.length * FAMILY.length)) {
            name += " " + number;  // the name lists start to repeat here
        }
        String sector = company ? SECTORS[random.nextInt(SECTORS.length)] : OCCUPATIONS[random.nextInt(OCCUPATIONS.length)];
        Instant lastReviewed = now.minus(60 + random.nextInt(120), ChronoUnit.DAYS);
        LocalDate onboarded = today.minusDays(400 + random.nextInt(1500));
        DueDiligenceStatus status = DueDiligenceStatus.COMPLETE;
        LocalDate nextReview = today.plusDays(60 + random.nextInt(300));
        if (levels.contains(DILIGENCE_REVIEW_DUE)) {
            status = DueDiligenceStatus.REVIEW_DUE;
            nextReview = today.minusDays(5 + random.nextInt(25));
        } else if (levels.contains(DILIGENCE_INCOMPLETE)) {
            status = DueDiligenceStatus.INCOMPLETE;
            nextReview = today.plusDays(7 + random.nextInt(21));
        }
        return new CustomerProfile("CUS-" + number, name, company ? CustomerType.COMPANY : CustomerType.INDIVIDUAL,
                sector, onboarded, status, lastReviewed, nextReview);
    }

    /** Picks one level per dimension. Customers with a higher tier draw from the riskier end of every list. */
    private static List<FactorLevel> randomLevels(boolean company, Random random) {
        int roll = random.nextInt(100);
        int tier = roll < 45 ? 0 : roll < 75 ? 1 : roll < 90 ? 2 : 3;
        List<FactorLevel> levels = new ArrayList<>();
        levels.add(company ? pick(tier, random, COMPANY_SIMPLE, COMPANY_LAYERED, COMPANY_COMPLEX) : INDIVIDUAL);
        levels.add(pick(tier, random, JURISDICTION_STANDARD, JURISDICTION_ELEVATED, JURISDICTION_HIGH));
        levels.add(pick(tier, random, BASIC_ACCOUNT, PAYMENTS_AND_CARDS, CROSS_BORDER_PAYMENTS, CASH_INTENSIVE));
        levels.add(pick(tier, random, VOLUME_LOW, VOLUME_MODERATE, VOLUME_HIGH, VOLUME_HIGH_VARIED));
        FactorLevel screening = pick(tier, random, SCREENING_CLEAR, SCREENING_RESOLVED, SCREENING_PENDING,
                SCREENING_CONFIRMED);
        if (random.nextInt(12) > 0) {
            levels.add(screening);  // otherwise left out, to show how missing data is scored
        }
        levels.add(pick(tier, random, BEHAVIOUR_CONSISTENT, BEHAVIOUR_MINOR_DEVIATION, BEHAVIOUR_MATERIAL_DEVIATION));
        levels.add(pick(tier, random, DILIGENCE_CURRENT, DILIGENCE_CURRENT, DILIGENCE_INCOMPLETE,
                DILIGENCE_REVIEW_DUE));
        return List.copyOf(levels);
    }

    private static FactorLevel pick(int tier, Random random, FactorLevel... lowToHigh) {
        int last = lowToHigh.length - 1;
        int centre = (last * tier + 2) / 3;
        int step = random.nextInt(4) == 0 ? 1 : 0;
        return lowToHigh[Math.min(centre + step, last)];
    }

    private static List<FactorLevel> withoutConcerns(List<FactorLevel> levels) {
        return levels.stream().map(level -> switch (level) {
            case BEHAVIOUR_MATERIAL_DEVIATION, BEHAVIOUR_MINOR_DEVIATION -> BEHAVIOUR_CONSISTENT;
            case DILIGENCE_REVIEW_DUE, DILIGENCE_INCOMPLETE -> DILIGENCE_CURRENT;
            case SCREENING_PENDING, SCREENING_CONFIRMED -> SCREENING_CLEAR;
            default -> level;
        }).toList();
    }
}

package dev.akashmg.dealpilot.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
public class Deal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String company;

    @Column(nullable = false)
    private String title;

    private String contactName;
    private String contactEmail;
    private String owner;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Stage stage = Stage.LEAD;

    @Column(length = 500)
    private String nextStep;
    private LocalDate nextStepDue;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "deal_risk", joinColumns = @JoinColumn(name = "deal_id"))
    @Column(name = "risk", length = 300)
    private Set<String> risks = new LinkedHashSet<>();

    private Instant createdAt = Instant.now();
    private Instant lastActivityAt = Instant.now();

    @OneToMany(mappedBy = "deal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<Activity> activities = new ArrayList<>();

    protected Deal() {}

    public Deal(String company, String title, String contactName, String contactEmail, String owner, BigDecimal amount) {
        this.company = company;
        this.title = title;
        this.contactName = contactName;
        this.contactEmail = contactEmail;
        this.owner = owner;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public String getCompany() { return company; }
    public String getTitle() { return title; }
    public String getContactName() { return contactName; }
    public String getContactEmail() { return contactEmail; }
    public String getOwner() { return owner; }
    public BigDecimal getAmount() { return amount; }
    public Stage getStage() { return stage; }
    public String getNextStep() { return nextStep; }
    public LocalDate getNextStepDue() { return nextStepDue; }
    public Set<String> getRisks() { return risks; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActivityAt() { return lastActivityAt; }
    public List<Activity> getActivities() { return activities; }

    public void setStage(Stage stage) { this.stage = stage; }
    public void setNextStep(String nextStep) { this.nextStep = nextStep; }
    public void setNextStepDue(LocalDate nextStepDue) { this.nextStepDue = nextStepDue; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public void setLastActivityAt(Instant lastActivityAt) { this.lastActivityAt = lastActivityAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public void addActivity(Activity activity) {
        activities.add(0, activity);
        activity.setDeal(this);
    }
}

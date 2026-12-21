package com.travelplanner.trip.entity;

import com.fasterxml.jackson.databind.JsonNode;
import com.travelplanner.itinerary.dto.CostBasis;
import com.travelplanner.itinerary.dto.Slot;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Một mục đã lưu vào chuyến đi: phòng, quán, điểm check-in, dịch vụ hoặc mục tự nhập. */
@Entity
@Table(name = "trip_items")
public class TripItem {

    @Id
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false)
    private ItemType itemType;

    @Column(name = "place_id")
    private String placeId;

    @Column(nullable = false)
    private String name;

    private Double lat;
    private Double lon;

    @Column(name = "day_index")
    private Integer dayIndex;

    @Enumerated(EnumType.STRING)
    private Slot slot;

    @Column(name = "est_cost_vnd")
    private Long estCostVnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "cost_basis", nullable = false)
    private CostBasis costBasis;

    private int quantity;

    private String note;

    /** Bản chụp thẻ lúc thêm, để chuyến đi vẫn hiện đúng khi cache điểm đến đổi. */
    @JdbcTypeCode(SqlTypes.JSON)
    private JsonNode snapshot;

    @Column(name = "added_by")
    private String addedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ItemStatus status = ItemStatus.CONFIRMED;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_status")
    private BookingStatus bookingStatus;

    @Column(name = "booking_code")
    private String bookingCode;

    @Column(name = "ticket_url")
    private String ticketUrl;

    /** Danh sách tên thành viên tham gia, phân cách bằng dấu xuống dòng (NULL/rỗng = cả đoàn). */
    @Column(name = "participant_names")
    private String participantNames;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TripItem() {
    }

    public TripItem(UUID tripId, ItemType itemType, String placeId, String name, Double lat, Double lon,
                    Integer dayIndex, Slot slot, Long estCostVnd, CostBasis costBasis, int quantity, String note,
                    JsonNode snapshot, String addedBy, Instant now) {
        this(tripId, itemType, placeId, name, lat, lon, dayIndex, slot, estCostVnd, costBasis, quantity, note,
                snapshot, addedBy, ItemStatus.CONFIRMED, null, null, null, null, null, now);
    }

    public TripItem(UUID tripId, ItemType itemType, String placeId, String name, Double lat, Double lon,
                    Integer dayIndex, Slot slot, Long estCostVnd, CostBasis costBasis, int quantity, String note,
                    JsonNode snapshot, String addedBy, ItemStatus status, String phone, BookingStatus bookingStatus,
                    String bookingCode, String ticketUrl, List<String> participantNames, Instant now) {
        this.id = UUID.randomUUID();
        this.tripId = tripId;
        this.itemType = itemType;
        this.placeId = placeId;
        this.name = name;
        this.lat = lat;
        this.lon = lon;
        this.dayIndex = dayIndex;
        this.slot = slot;
        this.estCostVnd = estCostVnd;
        this.costBasis = costBasis;
        this.quantity = quantity;
        this.note = note;
        this.snapshot = snapshot;
        this.addedBy = addedBy;
        this.status = status == null ? ItemStatus.CONFIRMED : status;
        this.phone = phone;
        this.bookingStatus = bookingStatus;
        this.bookingCode = bookingCode;
        this.ticketUrl = ticketUrl;
        setParticipantNames(participantNames);
        this.createdAt = now;
    }

    public void schedule(Integer dayIndex, Slot slot) {
        this.dayIndex = dayIndex;
        this.slot = slot;
    }

    public void setCost(Long estCostVnd, CostBasis basis, Integer quantity) {
        this.estCostVnd = estCostVnd;
        if (basis != null) this.costBasis = basis;
        if (quantity != null) this.quantity = quantity;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public void setStatus(ItemStatus status) {
        this.status = status == null ? ItemStatus.CONFIRMED : status;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setBookingStatus(BookingStatus bookingStatus) {
        this.bookingStatus = bookingStatus;
    }

    public void setBookingCode(String bookingCode) {
        this.bookingCode = bookingCode;
    }

    public void setTicketUrl(String ticketUrl) {
        this.ticketUrl = ticketUrl;
    }

    public void setParticipantNames(List<String> names) {
        if (names == null || names.isEmpty()) {
            this.participantNames = null;
        } else {
            this.participantNames = String.join("\n", names);
        }
    }

    public List<String> getParticipantList() {
        if (participantNames == null || participantNames.isBlank()) return List.of();
        return Arrays.stream(participantNames.split("\n")).filter(s -> !s.isBlank()).toList();
    }

    public UUID getId() { return id; }
    public UUID getTripId() { return tripId; }
    public ItemType getItemType() { return itemType; }
    public String getPlaceId() { return placeId; }
    public String getName() { return name; }
    public Double getLat() { return lat; }
    public Double getLon() { return lon; }
    public Integer getDayIndex() { return dayIndex; }
    public Slot getSlot() { return slot; }
    public Long getEstCostVnd() { return estCostVnd; }
    public CostBasis getCostBasis() { return costBasis; }
    public int getQuantity() { return quantity; }
    public String getNote() { return note; }
    public JsonNode getSnapshot() { return snapshot; }
    public String getAddedBy() { return addedBy; }
    public ItemStatus getStatus() { return status == null ? ItemStatus.CONFIRMED : status; }
    public String getPhone() { return phone; }
    public BookingStatus getBookingStatus() { return bookingStatus; }
    public String getBookingCode() { return bookingCode; }
    public String getTicketUrl() { return ticketUrl; }
    public Instant getCreatedAt() { return createdAt; }
}

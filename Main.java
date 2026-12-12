import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class Main {

    // --- 1. Кастомные исключения ---
    static class SeatAlreadyBookedException extends Exception {
        public SeatAlreadyBookedException(String message) { super(message); }
    }

    static class EventSoldOutException extends Exception {
        public EventSoldOutException(String message) { super(message); }
    }

    static class EventNotFoundException extends Exception {
        public EventNotFoundException(String message) { super(message); }
    }

    // --- 2. Интерфейсы и стратегия цены ---
    interface Bookable {
        boolean isSeatAvailable(int seatNumber);
        void bookSeat(int seatNumber) throws SeatAlreadyBookedException, EventSoldOutException;
        int getAvailableSeatsCount();
    }

    @FunctionalInterface
    interface PricingStrategy {
        double calculatePrice(double basePrice);
    }

    enum TicketType implements PricingStrategy {
        STANDARD(price -> price),
        STUDENT(price -> price * 0.8),
        VIP(price -> price * 1.5);

        private final PricingStrategy strategy;

        TicketType(PricingStrategy strategy) { this.strategy = strategy; }

        @Override
        public double calculatePrice(double basePrice) {
            return strategy.calculatePrice(basePrice);
        }
    }

    // --- 3. Иерархия событий (3 уровня: Event -> Movie -> IMAXMovie, плюс Concert) ---
    static abstract class Event implements Bookable, Comparable<Event> {
        private final String id;
        private final String title;
        private final LocalDateTime dateTime;
        private final double basePrice;
        private final int totalSeats;
        private final Set<Integer> bookedSeats = new HashSet<>();

        public Event(String id, String title, LocalDateTime dateTime, double basePrice, int totalSeats) {
            if (basePrice < 0 || totalSeats <= 0) {
                throw new IllegalArgumentException("Price must be >= 0 and total seats > 0");
            }
            this.id = id;
            this.title = title;
            this.dateTime = dateTime;
            this.basePrice = basePrice;
            this.totalSeats = totalSeats;
        }

        public abstract String getEventDetails();

        protected double getEffectiveBasePrice() { return basePrice; }

        public double calculateFinalPrice(TicketType type) {
            return type.calculatePrice(getEffectiveBasePrice());
        }

        @Override
        public boolean isSeatAvailable(int seatNumber) {
            return seatNumber >= 1 && seatNumber <= totalSeats && !bookedSeats.contains(seatNumber);
        }

        @Override
        public void bookSeat(int seatNumber) throws SeatAlreadyBookedException, EventSoldOutException {
            if (getAvailableSeatsCount() == 0) {
                throw new EventSoldOutException("Event '" + title + "' is completely sold out!");
            }
            if (seatNumber < 1 || seatNumber > totalSeats) {
                throw new IllegalArgumentException("Seat number must be between 1 and " + totalSeats);
            }
            if (!bookedSeats.add(seatNumber)) {
                throw new SeatAlreadyBookedException("Seat #" + seatNumber + " is already booked!");
            }
        }

        public void restoreBookedSeat(int seatNumber) { bookedSeats.add(seatNumber); }

        @Override
        public int getAvailableSeatsCount() { return totalSeats - bookedSeats.size(); }

        @Override
        public int compareTo(Event other) { return this.dateTime.compareTo(other.dateTime); }

        public String getId() { return id; }
        public String getTitle() { return title; }
        public LocalDateTime getDateTime() { return dateTime; }
        public double getBasePrice() { return basePrice; }
        public int getTotalSeats() { return totalSeats; }

        @Override
        public String toString() {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            return String.format("[%s] %s | Date: %s | Base Price: %.2f KZT | Free seats: %d/%d | %s",
                    id, title, dateTime.format(fmt), getEffectiveBasePrice(),
                    getAvailableSeatsCount(), totalSeats, getEventDetails());
        }
    }

    static class Movie extends Event {
        private final String genre;
        private final int durationMinutes;

        public Movie(String id, String title, LocalDateTime dateTime, double basePrice,
                     int totalSeats, String genre, int durationMinutes) {
            super(id, title, dateTime, basePrice, totalSeats);
            this.genre = genre;
            this.durationMinutes = durationMinutes;
        }

        public String getGenre() { return genre; }
        public int getDurationMinutes() { return durationMinutes; }

        @Override
        public String getEventDetails() {
            return "Movie (" + genre + ", " + durationMinutes + " min)";
        }
    }

    static class IMAXMovie extends Movie {
        private final boolean is3D;
        private final double imaxSurcharge;

        public IMAXMovie(String id, String title, LocalDateTime dateTime, double basePrice,
                         int totalSeats, String genre, int durationMinutes, boolean is3D, double imaxSurcharge) {
            super(id, title, dateTime, basePrice, totalSeats, genre, durationMinutes);
            this.is3D = is3D;
            this.imaxSurcharge = imaxSurcharge;
        }

        public boolean is3D() { return is3D; }
        public double getImaxSurcharge() { return imaxSurcharge; }

        @Override
        protected double getEffectiveBasePrice() {
            return super.getBasePrice() + imaxSurcharge;
        }

        @Override
        public String getEventDetails() {
            return "IMAX " + (is3D ? "3D " : "2D ") + super.getEventDetails();
        }
    }

    static class Concert extends Event {
        private final String artist;
        private final String venue;

        public Concert(String id, String title, LocalDateTime dateTime, double basePrice,
                       int totalSeats, String artist, String venue) {
            super(id, title, dateTime, basePrice, totalSeats);
            this.artist = artist;
            this.venue = venue;
        }

        public String getArtist() { return artist; }
        public String getVenue() { return venue; }

        @Override
        public String getEventDetails() {
            return "Concert by " + artist + " @ " + venue;
        }
    }

    // --- 4. Билет ---
    static class Ticket {
        private final String ticketId;
        private final String eventId;
        private final String eventTitle;
        private final String customerName;
        private final int seatNumber;
        private final TicketType ticketType;
        private final double finalPrice;
        private final LocalDateTime purchaseTime;

        public Ticket(String ticketId, String eventId, String eventTitle, String customerName,
                      int seatNumber, TicketType ticketType, double finalPrice, LocalDateTime purchaseTime) {
            this.ticketId = ticketId;
            this.eventId = eventId;
            this.eventTitle = eventTitle;
            this.customerName = customerName;
            this.seatNumber = seatNumber;
            this.ticketType = ticketType;
            this.finalPrice = finalPrice;
            this.purchaseTime = purchaseTime;
        }

        public String getTicketId() { return ticketId; }
        public String getEventId() { return eventId; }
        public String getEventTitle() { return eventTitle; }
        public String getCustomerName() { return customerName; }
        public int getSeatNumber() { return seatNumber; }
        public TicketType getTicketType() { return ticketType; }
        public double getFinalPrice() { return finalPrice; }
        public LocalDateTime getPurchaseTime() { return purchaseTime; }

        @Override
        public String toString() {
            return String.format("Ticket #%s | Event: %s (%s) | Customer: %s | Seat: #%d | Type: %s | Price: %.2f KZT",
                    ticketId, eventTitle, eventId, customerName, seatNumber, ticketType, finalPrice);
        }
    }

    // --- 5. Generic-репозиторий ---
    interface Repository<T, ID> {
        void save(ID id, T entity);
        Optional<T> findById(ID id);
        List<T> findAll();
    }

    static class InMemoryRepository<T, ID> implements Repository<T, ID> {
        private final Map<ID, T> storage = new LinkedHashMap<>();

        @Override
        public void save(ID id, T entity) { storage.put(id, entity); }

        @Override
        public Optional<T> findById(ID id) { return Optional.ofNullable(storage.get(id)); }

        @Override
        public List<T> findAll() { return new ArrayList<>(storage.values()); }
    }

    // --- 6. Бизнес-логика и Stream API ---
    static class BookingService {
        private final Repository<Event, String> eventRepository;
        private final Repository<Ticket, String> ticketRepository;

        public BookingService(Repository<Event, String> eventRepository,
                              Repository<Ticket, String> ticketRepository) {
            this.eventRepository = eventRepository;
            this.ticketRepository = ticketRepository;
        }

        public void addEvent(Event event) { eventRepository.save(event.getId(), event); }

        public List<Event> getAllEventsSortedByDate() {
            List<Event> events = eventRepository.findAll();
            events.sort(null);
            return events;
        }

        public List<Event> getEventsSortedByPrice() {
            return eventRepository.findAll().stream()
                    .sorted(Comparator.comparingDouble(Event::getBasePrice))
                    .collect(Collectors.toList());
        }

        public List<Event> searchAvailableEvents(String keyword) {
            String lower = keyword.toLowerCase();
            return eventRepository.findAll().stream()
                    .filter(e -> e.getAvailableSeatsCount() > 0)
                    .filter(e -> e.getTitle().toLowerCase().contains(lower)
                            || e.getEventDetails().toLowerCase().contains(lower))
                    .collect(Collectors.toList());
        }

        public Ticket bookTicket(String eventId, String customerName, int seatNumber, TicketType type)
                throws EventNotFoundException, SeatAlreadyBookedException, EventSoldOutException {
            Event event = eventRepository.findById(eventId)
                    .orElseThrow(() -> new EventNotFoundException("Event with ID '" + eventId + "' not found."));

            event.bookSeat(seatNumber);
            double finalPrice = event.calculateFinalPrice(type);
            String ticketId = "TCK-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            Ticket ticket = new Ticket(ticketId, event.getId(), event.getTitle(),
                    customerName, seatNumber, type, finalPrice, LocalDateTime.now());

            ticketRepository.save(ticketId, ticket);
            return ticket;
        }

        public List<Ticket> getAllTickets() { return ticketRepository.findAll(); }

        public double calculateTotalRevenue() {
            return ticketRepository.findAll().stream()
                    .mapToDouble(Ticket::getFinalPrice)
                    .sum();
        }

        public Map<String, Long> getTicketsSoldPerEvent() {
            return ticketRepository.findAll().stream()
                    .collect(Collectors.groupingBy(Ticket::getEventTitle, Collectors.counting()));
        }
    }

    // --- 7. Сохранение и загрузка в файлы ---
    static class FileStorageService {
        private final Path eventsFile;
        private final Path ticketsFile;

        public FileStorageService(String dataDir) {
            Path dir = Path.of(dataDir);
            this.eventsFile = dir.resolve("events.csv");
            this.ticketsFile = dir.resolve("tickets.csv");
        }

        public void saveAll(Repository<Event, String> eventRepo, Repository<Ticket, String> ticketRepo) {
            try {
                Files.createDirectories(eventsFile.getParent());
                List<String> eventLines = new ArrayList<>();
                for (Event e : eventRepo.findAll()) {
                    if (e instanceof IMAXMovie imax) {
                        eventLines.add(String.join(";", "IMAX", imax.getId(), imax.getTitle(),
                                imax.getDateTime().toString(), String.valueOf(imax.getBasePrice()),
                                String.valueOf(imax.getTotalSeats()), imax.getGenre(),
                                String.valueOf(imax.getDurationMinutes()), String.valueOf(imax.is3D()),
                                String.valueOf(imax.getImaxSurcharge())));
                    } else if (e instanceof Movie m) {
                        eventLines.add(String.join(";", "MOVIE", m.getId(), m.getTitle(),
                                m.getDateTime().toString(), String.valueOf(m.getBasePrice()),
                                String.valueOf(m.getTotalSeats()), m.getGenre(),
                                String.valueOf(m.getDurationMinutes())));
                    } else if (e instanceof Concert c) {
                        eventLines.add(String.join(";", "CONCERT", c.getId(), c.getTitle(),
                                c.getDateTime().toString(), String.valueOf(c.getBasePrice()),
                                String.valueOf(c.getTotalSeats()), c.getArtist(), c.getVenue()));
                    }
                }
                Files.write(eventsFile, eventLines);

                List<String> ticketLines = new ArrayList<>();
                for (Ticket t : ticketRepo.findAll()) {
                    ticketLines.add(String.join(";", t.getTicketId(), t.getEventId(), t.getEventTitle(),
                            t.getCustomerName(), String.valueOf(t.getSeatNumber()),
                            t.getTicketType().name(), String.valueOf(t.getFinalPrice()),
                            t.getPurchaseTime().toString()));
                }
                Files.write(ticketsFile, ticketLines);
            } catch (IOException ex) {
                System.err.println("Error saving data: " + ex.getMessage());
            }
        }

        public boolean loadAll(Repository<Event, String> eventRepo, Repository<Ticket, String> ticketRepo) {
            if (!Files.exists(eventsFile)) return false;
            try {
                for (String line : Files.readAllLines(eventsFile)) {
                    if (line.isBlank()) continue;
                    String[] p = line.split(";");
                    Event event = switch (p[0]) {
                        case "IMAX" -> new IMAXMovie(p[1], p[2], LocalDateTime.parse(p[3]),
                                Double.parseDouble(p[4]), Integer.parseInt(p[5]), p[6],
                                Integer.parseInt(p[7]), Boolean.parseBoolean(p[8]), Double.parseDouble(p[9]));
                        case "MOVIE" -> new Movie(p[1], p[2], LocalDateTime.parse(p[3]),
                                Double.parseDouble(p[4]), Integer.parseInt(p[5]), p[6],
                                Integer.parseInt(p[7]));
                        case "CONCERT" -> new Concert(p[1], p[2], LocalDateTime.parse(p[3]),
                                Double.parseDouble(p[4]), Integer.parseInt(p[5]), p[6], p[7]);
                        default -> null;
                    };
                    if (event != null) eventRepo.save(event.getId(), event);
                }

                if (Files.exists(ticketsFile)) {
                    for (String line : Files.readAllLines(ticketsFile)) {
                        if (line.isBlank()) continue;
                        String[] p = line.split(";");
                        Ticket ticket = new Ticket(p[0], p[1], p[2], p[3],
                                Integer.parseInt(p[4]), TicketType.valueOf(p[5]),
                                Double.parseDouble(p[6]), LocalDateTime.parse(p[7]));
                        ticketRepo.save(ticket.getTicketId(), ticket);
                        eventRepo.findById(ticket.getEventId())
                                .ifPresent(ev -> ev.restoreBookedSeat(ticket.getSeatNumber()));
                    }
                }
                return true;
            } catch (Exception ex) {
                return false;
            }
        }
    }

    // --- 8. Запуск программы ---
    public static void main(String[] args) {
        Repository<Event, String> eventRepo = new InMemoryRepository<>();
        Repository<Ticket, String> ticketRepo = new InMemoryRepository<>();
        BookingService bookingService = new BookingService(eventRepo, ticketRepo);
        FileStorageService storageService = new FileStorageService("data");

        if (!storageService.loadAll(eventRepo, ticketRepo)) {
            bookingService.addEvent(new Movie("MOV-1", "Dune: Part Two",
                    LocalDateTime.now().plusDays(1).withHour(19).withMinute(30),
                    2500, 20, "Sci-Fi", 166));
            bookingService.addEvent(new IMAXMovie("IMX-1", "Interstellar IMAX",
                    LocalDateTime.now().plusDays(2).withHour(21).withMinute(0),
                    3500, 15, "Sci-Fi", 169, true, 1200));
            bookingService.addEvent(new Concert("CON-1", "Dimash Qudaibergen Live",
                    LocalDateTime.now().plusDays(5).withHour(20).withMinute(0),
                    15000, 10, "Dimash", "Astana Arena"));
        }

        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                System.out.println("\n=== EVENT & CINEMA TICKET BOOKING SYSTEM ===");
                System.out.println("1. View all events (sorted by date)");
                System.out.println("2. View all events (sorted by price)");
                System.out.println("3. Search available events");
                System.out.println("4. View seat map for an event");
                System.out.println("5. Book a ticket");
                System.out.println("6. View all booked tickets");
                System.out.println("7. Revenue & sales statistics");
                System.out.println("0. Save & Exit");
                System.out.print("Choose an option: ");

                String choice = scanner.nextLine().trim();
                try {
                    switch (choice) {
                        case "1" -> bookingService.getAllEventsSortedByDate().forEach(System.out::println);
                        case "2" -> bookingService.getEventsSortedByPrice().forEach(System.out::println);
                        case "3" -> {
                            System.out.print("Enter keyword: ");
                            bookingService.searchAvailableEvents(scanner.nextLine().trim())
                                    .forEach(System.out::println);
                        }
                        case "4" -> {
                            System.out.print("Enter Event ID (e.g., MOV-1): ");
                            String id = scanner.nextLine().trim();
                            eventRepo.findById(id).ifPresentOrElse(ev -> {
                                for (int i = 1; i <= ev.getTotalSeats(); i++) {
                                    System.out.print(ev.isSeatAvailable(i) ? String.format("[%2d] ", i) : "[ X] ");
                                    if (i % 5 == 0) System.out.println();
                                }
                                System.out.println();
                            }, () -> System.out.println("Event not found."));
                        }
                        case "5" -> {
                            System.out.print("Enter Event ID: ");
                            String eventId = scanner.nextLine().trim();
                            System.out.print("Enter your name: ");
                            String name = scanner.nextLine().trim();
                            System.out.print("Enter seat number: ");
                            int seat = Integer.parseInt(scanner.nextLine().trim());
                            System.out.print("Type (STANDARD, STUDENT, VIP): ");
                            TicketType type = TicketType.valueOf(scanner.nextLine().trim().toUpperCase());

                            Ticket t = bookingService.bookTicket(eventId, name, seat, type);
                            storageService.saveAll(eventRepo, ticketRepo);
                            System.out.println("Booked! " + t);
                        }
                        case "6" -> bookingService.getAllTickets().forEach(System.out::println);
                        case "7" -> {
                            System.out.printf("Total Revenue: %.2f KZT%n", bookingService.calculateTotalRevenue());
                            bookingService.getTicketsSoldPerEvent()
                                    .forEach((k, v) -> System.out.println(" - " + k + ": " + v));
                        }
                        case "0" -> {
                            storageService.saveAll(eventRepo, ticketRepo);
                            running = false;
                        }
                        default -> System.out.println("Invalid option.");
                    }
                } catch (Exception e) {
                    System.out.println("Error: " + e.getMessage());
                }
            }
        }
    }
}
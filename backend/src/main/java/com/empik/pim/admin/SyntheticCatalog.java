package com.empik.pim.admin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/** Polish demo content and the rules that keep generated listings coherent. */
final class SyntheticCatalog {
    private static final List<Department> DEPARTMENTS = loadDepartments();
    private static final Map<String, Dictionary> DICTIONARIES = loadDictionaries();
    private static final List<Attribute> ATTRIBUTES = loadAttributes();
    private static final List<String> SERIES = List.of("Jarzębina", "Sosnowy Szlak", "Pracownia Północ",
            "Morski Brzeg", "Polana", "Wydmy", "Cicha Dolina", "Brzoza", "Poranek", "Świetlik",
            "Nadbrzeże", "Kasztan", "Południk", "Słoneczny Sad", "Leśna Przystań", "Zorza");
    private static final List<String> TITLE_START = List.of("Sekret", "Echa", "Po drugiej stronie", "Światło",
            "Kronika", "Ślad", "Opowieści", "Pod znakiem", "Na skraju", "Powrót do",
            "Wspomnienia z", "Droga do", "Listy z", "Zapiski z", "W stronę", "Brzask",
            "Cisza", "Zmierzch", "Przedświt", "Mapa");
    private static final List<String> TITLE_END = List.of("starego sadu", "północnej zatoki", "cichej doliny",
            "zielonego wzgórza", "szklanego domu", "bursztynowej wyspy", "końca szlaku", "brzegu Wisły",
            "lipowej alei", "sosnowej polany", "małego portu", "nocnego pociągu", "szarego miasta",
            "piaszczystej drogi", "leśnej przystani", "doliny rzeki", "mokrych wydm", "podmiejskiego ogrodu",
            "stacji kolejowej", "srebrnego jeziora");

    private SyntheticCatalog() {}

    record Department(int index, String code, String name, List<String> variants,
                      List<List<String>> families, List<String> productKinds) {}

    record Category(int parent, int depth, String name, Department department, int kind, int variant) {}

    record Dictionary(String code, String name, List<String> values) {}

    record Attribute(String code, String name, String type, String dictionary, boolean required,
                     boolean multiple, int min, int max, List<String> choices, int family) {}

    record Item(Category category, String name, String brand, String series, String variant,
                String author, String artist, String model, String medium, String format, String color,
                int mass, int tracks, boolean live, boolean booklet) {}

    static List<Category> categories() {
        List<Category> categories = new ArrayList<>();
        categories.add(new Category(-1, 1, "Katalog", DEPARTMENTS.getFirst(), 0, -1));
        for (Department department : DEPARTMENTS) {
            categories.add(new Category(0, 2, department.name(), department, 0, -1));
        }
        for (int family = 0; family < 4; family++) {
            for (Department department : DEPARTMENTS) {
                categories.add(new Category(1 + department.index(), 3,
                        department.families().get(family).getFirst(), department, family * 3, -1));
            }
        }
        int firstKind = categories.size();
        for (int kindOffset = 0; kindOffset < 3; kindOffset++) {
            for (int family = 0; family < 4; family++) {
                for (Department department : DEPARTMENTS) {
                    int parent = 1 + DEPARTMENTS.size() + family * DEPARTMENTS.size() + department.index();
                    categories.add(new Category(parent, 4, department.families().get(family).get(kindOffset + 1),
                            department, family * 3 + kindOffset, -1));
                }
            }
        }
        int afterKinds = categories.size();
        for (int variant = 0; variant < 3; variant++) {
            for (int parent = firstKind; parent < afterKinds; parent++) {
                Category kind = categories.get(parent);
                int variantIndex = categories.size();
                categories.add(new Category(parent, 5, kind.department().variants().get(variant),
                        kind.department(), kind.kind(), variant));
                if (variant == 0 && kind.kind() % 3 == 0) {
                    categories.add(new Category(variantIndex, 6, "Nowości", kind.department(), kind.kind(), variant));
                }
            }
        }
        return List.copyOf(categories.subList(0, 500));
    }

    static List<Integer> sellableCategories(List<Category> categories) {
        boolean[] hasChildren = new boolean[categories.size()];
        for (Category category : categories) {
            if (category.parent() >= 0) hasChildren[category.parent()] = true;
        }
        return java.util.stream.IntStream.range(0, categories.size()).filter(i -> !hasChildren[i]).boxed().toList();
    }

    static List<Attribute> attributes() {
        return ATTRIBUTES;
    }

    static List<Dictionary> dictionaries(int modelCount) {
        List<Dictionary> dictionaries = new ArrayList<>(DICTIONARIES.values());
        dictionaries.add(new Dictionary("models", "Modele urządzeń",
                java.util.stream.IntStream.range(0, modelCount).mapToObj(SyntheticCatalog::model).toList()));
        return dictionaries;
    }

    // The prefix 200 is used here for locally scoped synthetic identifiers.
    static String ean(int index) {
        String body = Long.toString(200_000_000_000L + index);
        int sum = 0;
        for (int digit = 0; digit < body.length(); digit++) {
            sum += (body.charAt(digit) - '0') * (digit % 2 == 0 ? 1 : 3);
        }
        return body + (10 - sum % 10) % 10;
    }

    static Item item(Category category, int modelCount, Random random) {
        Department department = category.department();
        int kind = category.kind();
        int edition = category.variant() >= 0 ? category.variant() : random.nextInt(3);
        String variant = department.variants().get(edition);
        String brand = values("brands").get(department.index() * 3 + random.nextInt(3));
        String series = pick(SERIES, random);
        String author = pick(values("authors"), random);
        String artist = pick(values("artists"), random);
        int modelsForKind = modelCount <= kind ? 0 : (modelCount - 1 - kind) / 12 + 1;
        int modelIndex = modelsForKind == 0 ? random.nextInt(modelCount) : kind + 12 * random.nextInt(modelsForKind);
        String model = model(modelIndex);
        if (department.code().equals("electronics")) {
            brand = values("brands").get(department.index() * 3 + modelIndex / 12 % 3);
        }
        String medium = pick(values("media"), random);
        String format = pick(values("formats"), random);
        String noun = department.productKinds().get(kind);
        String color = pick(values("colors"), random);
        int mass = switch (department.code()) {
            case "home" -> random.nextInt(220, 1801);
            case "travel", "sports" -> random.nextInt(100, 1201);
            case "electronics" -> random.nextInt(50, 701);
            case "toys" -> random.nextInt(100, 801);
            default -> random.nextInt(110, 601);
        };
        int tracks = random.nextInt(6, 19);
        boolean live = random.nextInt(6) == 0;
        boolean booklet = random.nextInt(4) != 0;
        String start = department.code().equals("books") ? switch (kind) {
            case 1 -> pick(List.of("Kronika", "Wspomnienia z", "Listy z", "Historia"), random);
            case 3, 5 -> pick(List.of("Sprawa", "Tajemnica", "Cień", "Szyfr"), random);
            case 6, 7, 8 -> pick(List.of("Bajki z", "Opowieści z", "Przygody z", "Historie z"), random);
            default -> pick(TITLE_START, random);
        } : pick(TITLE_START, random);
        String title = start + " " + pick(TITLE_END, random);
        String name = switch (department.code()) {
            case "books" -> title + " — " + author + " (" + variant.toLowerCase(Locale.ROOT) + ")";
            case "music" -> artist + " — " + title + " (" + medium + ")";
            case "electronics" -> noun + " " + brand + " " + model;
            case "games" -> noun + " „" + title + "”";
            case "stationery" -> noun + " " + series + " " + format;
            default -> noun + " „" + series + "” (" + color.toLowerCase(Locale.ROOT) + ")";
        };
        return new Item(category, name, brand, series, variant, author, artist, model, medium, format, color, mass, tracks, live, booklet);
    }

    static Object value(Attribute attribute, Item item, Random random) {
        int kind = item.category().kind();
        return switch (attribute.code()) {
            case "brand", "manufacturer" -> item.brand();
            case "model" -> item.model();
            case "publisher" -> pick(values("publishers"), random);
            case "label" -> item.brand();
            case "author" -> item.author();
            case "artist" -> item.artist();
            case "medium" -> item.medium();
            case "tracks" -> item.tracks();
            case "duration" -> item.tracks() * 4;
            case "track_average" -> 4;
            case "live" -> item.live();
            case "mix" -> item.live() ? "Koncertowy" : "Studyjny";
            case "album_format" -> item.live() ? "Album koncertowy" : "Album studyjny";
            case "booklet" -> item.booklet();
            case "color", "toy_color", "cover_color", "home_color", "sport_color", "art_colors", "travel_color" -> item.color();
            case "paper_format" -> item.format();
            case "paper_width" -> formatDimension(item.format(), 210, 148, 105);
            case "paper_height" -> formatDimension(item.format(), 297, 210, 148);
            case "series" -> item.series();
            case "edition" -> item.variant();
            case "language", "game_language" -> random.nextInt(10) < 8 ? "Polski" : pick(values("languages"), random);
            case "binding" -> item.variant().equals("Wydanie kolekcjonerskie") ? "Twarda" : pick(values("bindings"), random);
            case "pages" -> 16 * (kind == 8 ? 2 + random.nextInt(4) : 6 + random.nextInt(34));
            case "toy_material" -> switch (kind) {
                case 1 -> "Drewno bukowe";
                case 2 -> "Tworzywo ABS";
                case 6, 7, 8 -> pick(List.of("Drewno bukowe", "Karton", "Silikon"), random);
                default -> pick(values("toy_materials"), random);
            };
            case "toy_age" -> kind >= 6 && kind <= 8 ? 1 + random.nextInt(3) : 3 + random.nextInt(5);
            case "home_material" -> pick(switch (kind) {
                case 0, 1, 2, 10, 11 -> List.of("Ceramika", "Szkło", "Tworzywo ABS");
                case 8, 9 -> List.of("Drewno bukowe", "Bambus");
                default -> List.of("Drewno bukowe", "Ceramika", "Stal nierdzewna", "Tworzywo ABS", "Bambus");
            }, random);
            case "material" -> pick(List.of("Tworzywo ABS", "Aluminium", "Silikon"), random);
            case "connectivity" -> links(kind).getFirst();
            case "wireless" -> links(kind).stream().anyMatch(link -> link.equals("Wi-Fi") || link.equals("Bluetooth"));
            case "game_play" -> kind >= 9 ? "Kooperacyjny" : "Rywalizacyjny";
            case "voltage" -> kind == 6 || kind == 8 ? 12 : 5;
            case "device_weight", "toy_weight", "home_weight", "sport_weight", "art_unit_weight", "travel_weight" -> item.mass();
            case "pack_weight" -> item.mass() + 60 + 10 * (kind % 6);
            case "pack_width" -> 36 + kind % 5;
            case "pack_height" -> item.category().department().code().equals("travel") ? 55 : 36 + kind % 5;
            default -> switch (attribute.type()) {
                case "TEXT" -> pick(attribute.choices(), random);
                case "NUMBER" -> random.nextInt(attribute.min(), attribute.max() + 1);
                case "BOOLEAN" -> random.nextInt(100) < attribute.min();
                case "DICTIONARY" -> pick(values(attribute.dictionary()), random);
                default -> throw new IllegalStateException("Unknown catalog type " + attribute.type());
            };
        };
    }

    static boolean appliesToItem(Attribute attribute, Item item) {
        return switch (attribute.code()) {
            case "booklet_pages", "booklet_language", "printed_lyrics", "liner_notes" -> item.booklet();
            default -> true;
        };
    }

    static String additionalValue(Attribute attribute, Item item, String first, Random random) {
        List<String> allowed = attribute.code().equals("connectivity")
                ? links(item.category().kind()) : values(attribute.dictionary());
        int index = allowed.indexOf(first);
        return allowed.get((index + random.nextInt(1, allowed.size())) % allowed.size());
    }

    private static List<String> links(int kind) {
        return switch (kind) {
            case 0 -> List.of("Bluetooth", "Minijack 3,5 mm");
            case 1 -> List.of("Bluetooth", "USB-C");
            case 2 -> List.of("HDMI", "Bluetooth");
            case 3, 4, 5 -> List.of("USB-C", "USB-A");
            case 6, 8 -> List.of("Wi-Fi", "Ethernet");
            case 7 -> List.of("Wi-Fi", "Ethernet");
            default -> List.of("Wi-Fi", "Bluetooth", "USB-C");
        };
    }

    private static int formatDimension(String format, int a4, int a5, int a6) {
        return format.equals("A4") ? a4 : format.equals("A5") ? a5 : a6;
    }

    private static String model(int index) {
        return SERIES.get(index / 12 % SERIES.size()) + " M" + (100_000L + index);
    }

    private static List<String> values(String dictionary) {
        return DICTIONARIES.get(dictionary).values();
    }

    private static <T> T pick(List<T> values, Random random) {
        return values.get(random.nextInt(values.size()));
    }

    private static List<Department> loadDepartments() {
        Map<String, List<String>> names = new LinkedHashMap<>();
        for (String[] row : read("product-kinds.tsv")) names.put(row[0], split(row[1]));
        List<Department> departments = new ArrayList<>();
        for (String[] row : read("departments.tsv")) {
            List<List<String>> families = java.util.Arrays.stream(row[3].split(";")).map(SyntheticCatalog::split).toList();
            departments.add(new Department(departments.size(), row[0], row[1], split(row[2]), families, names.get(row[0])));
        }
        return List.copyOf(departments);
    }

    private static Map<String, Dictionary> loadDictionaries() {
        Map<String, Dictionary> dictionaries = new LinkedHashMap<>();
        for (String[] row : read("dictionaries.tsv")) {
            dictionaries.put(row[0], new Dictionary(row[0], row[1], split(row[2])));
        }
        return dictionaries;
    }

    private static List<Attribute> loadAttributes() {
        Map<String, List<Attribute>> scoped = new LinkedHashMap<>();
        for (String[] row : read("attributes.tsv")) {
            String rule = row[3];
            boolean required = rule.endsWith("!");
            boolean multiple = rule.endsWith("*");
            int family = row.length > 4 ? Integer.parseInt(row[4]) : -1;
            String value = rule.substring(2, rule.length() - (required || multiple ? 1 : 0));
            Attribute attribute = switch (rule.charAt(0)) {
                case 'd' -> new Attribute(row[1], row[2], "DICTIONARY", value, required, multiple, 0, 0, List.of(), family);
                case 't' -> new Attribute(row[1], row[2], "TEXT", null, required, multiple, 0, 0, split(value), family);
                case 'b' -> new Attribute(row[1], row[2], "BOOLEAN", null, required, multiple, Integer.parseInt(value), 0, List.of(), family);
                case 'n' -> {
                    String[] range = value.split(":");
                    yield new Attribute(row[1], row[2], "NUMBER", null, required, multiple,
                            Integer.parseInt(range[0]), Integer.parseInt(range[1]), List.of(), family);
                }
                default -> throw new IllegalStateException("Unknown catalog rule " + rule);
            };
            scoped.computeIfAbsent(row[0], key -> new ArrayList<>()).add(attribute);
        }
        List<Attribute> ordered = new ArrayList<>(scoped.get("common"));
        for (int index = 0; index < 29; index++) {
            for (Department department : DEPARTMENTS) ordered.add(scoped.get(department.code()).get(index));
        }
        return List.copyOf(ordered);
    }

    static List<Attribute> directAttributes(Category category, List<Attribute> selected) {
        if (category.depth() == 1) return selected.subList(0, Math.min(10, selected.size()));
        if (category.depth() > 3) return List.of();
        int family = category.depth() == 2 ? -1 : category.kind() / 3;
        List<Attribute> result = new ArrayList<>();
        for (int i = 10 + category.department().index(); i < selected.size(); i += DEPARTMENTS.size()) {
            Attribute attribute = selected.get(i);
            if (attribute.family() == family) result.add(attribute);
        }
        return result;
    }

    private static List<String[]> read(String file) {
        try (var reader = new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(SyntheticCatalog.class.getResourceAsStream("/catalog/" + file)), StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.isBlank()).map(line -> line.split("\\t", -1)).toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read catalog fixture " + file, exception);
        }
    }

    private static List<String> split(String value) {
        return List.of(value.split("\\|"));
    }
}

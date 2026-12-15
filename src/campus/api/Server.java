package campus.api;

import campus.data.CampusData;
import campus.demo.PatternScenarios;
import campus.model.*;
import campus.patterns.composite.ResourceComponent.Resource;
import campus.patterns.facade.CampusFacade;
import campus.patterns.singleton.CampusDataStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

public class Server {
    private record Raw(String type, String body, String filename) {
    }

    private final CampusFacade facade = new CampusFacade(CampusDataStore.getInstance().data());
    private final CampusData data = facade.data();
    private final Map<String, String> sessions = new HashMap<>();
    private final Path web = Path.of("web");

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        new Server().start(port);
    }

    private void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", this::api);
        server.createContext("/", this::files);
        server.start();
        System.out.println("Campus Reservations running at http://localhost:" + port);
    }

    private void files(HttpExchange ex) throws IOException {
        String p = ex.getRequestURI().getPath();
        Path file = web.resolve(p.equals("/") ? "index.html" : p.substring(1)).normalize();
        if (!file.startsWith(web) || !Files.isRegularFile(file)) {
            send(ex, 404, "text/plain", "Not found");
            return;
        }
        String name = file.getFileName().toString();
        String type = name.endsWith(".css") ? "text/css" : name.endsWith(".js") ? "text/javascript" : name.endsWith(".png") ? "image/png" : name.endsWith(".svg") ? "image/svg+xml" : "text/html";
        ex.getResponseHeaders().add("Content-Type", type + "; charset=utf-8");
        byte[] bytes = Files.readAllBytes(file);
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private void api(HttpExchange ex) throws IOException {
        int status = 200;
        Object result;
        try {
            Map<String, String> p = params(ex);
            String path = ex.getRequestURI().getPath().substring(5);
            synchronized (this) {
                if (path.equals("login")) {
                    User u = facade.login(p.getOrDefault("username", ""), p.getOrDefault("password", ""));
                    if (u == null) throw new SecurityException("Wrong username or password");
                    String token = UUID.randomUUID().toString();
                    sessions.put(token, u.id);
                    result = Map.of("token", token, "user", Views.user(u));
                } else {
                    String uid = sessions.get(ex.getRequestHeaders().getFirst("X-Token"));
                    if (uid == null) {
                        send(ex, 401, "application/json", Json.write(Map.of("error", "Please sign in")));
                        return;
                    }
                    facade.refresh();
                    result = route(path, p, data.user(uid));
                }
            }
        } catch (BookingException e) {
            status = e.conflict ? 409 : 400;
            result = Map.of("error", e.getMessage(), "conflict", e.conflict);
        } catch (IllegalStateException | IllegalArgumentException | java.time.DateTimeException e) {
            status = 400;
            result = Map.of("error", e.getMessage() == null ? "Invalid request" : e.getMessage());
        } catch (SecurityException e) {
            status = 403;
            result = Map.of("error", e.getMessage());
        } catch (Exception e) {
            status = 500;
            result = Map.of("error", "Unexpected error: " + e);
        }
        if (result instanceof Raw raw) {
            ex.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"" + raw.filename + "\"");
            send(ex, status, raw.type, raw.body);
        } else {
            send(ex, status, "application/json", Json.write(result));
        }
    }

    private Object route(String path, Map<String, String> p, User me) {
        switch (path) {
            case "me": return Views.user(me);
            case "clock": return Map.of("now", data.now());
            case "tree": return data.root.toTree();
            case "resources": {
                List<Map<String, Object>> out = new ArrayList<>();
                for (CampusFacade.SearchHit h : facade.search(me, p)) {
                    Map<String, Object> m = Views.resource(h.resource());
                    m.put("available", h.available());
                    m.put("accessProblem", h.accessProblem());
                    out.add(m);
                }
                return out;
            }
            case "schedule": {
                LocalDate day = LocalDate.parse(p.getOrDefault("date", data.now().toLocalDate().toString()));
                return Map.of("date", day, "rows", Views.schedule(data, day, me), "external", Views.external(data, me, day));
            }
            case "reservations": {
                boolean all = "all".equals(p.get("scope")) && me.role == Role.ADMIN;
                List<Reservation> list = new ArrayList<>();
                for (Reservation r : data.reservations) if (all || r.userId.equals(me.id)) list.add(r);
                list.sort(Comparator.comparing(r -> r.start));
                return list.stream().map(r -> Views.reservation(data, r)).toList();
            }
            case "approvals":
                return facade.pendingFor(me).stream().map(r -> Views.reservation(data, r)).toList();
            case "reserve":
                return Views.reservation(data, facade.reserve(me, p.get("resourceId"), p.get("date"), p.get("start"), p.get("end"),
                        p.get("purpose"), Integer.parseInt(p.getOrDefault("attendees", "1"))));
            case "modify": return Views.reservation(data, facade.modify(me, p.get("id"), p.get("date"), p.get("start"), p.get("end")));
            case "cancel": return Views.reservation(data, facade.cancel(me, p.get("id")));
            case "checkin": return Views.reservation(data, facade.checkIn(me, p.get("id")));
            case "approve": return Views.reservation(data, facade.decide(me, p.get("id"), true, null));
            case "reject": return Views.reservation(data, facade.decide(me, p.get("id"), false, p.get("reason")));
            case "sweep": return Map.of("released", facade.sweepNoShows(me));
            case "waitlist": {
                List<Map<String, Object>> out = new ArrayList<>();
                for (WaitlistEntry w : data.waitlist) if (w.userId.equals(me.id) || me.role == Role.ADMIN) out.add(Views.waitlist(data, w));
                return out;
            }
            case "waitlist/join": return Views.waitlist(data, facade.joinWaitlist(me, p.get("resourceId"), p.get("date"), p.get("start"), p.get("end")));
            case "waitlist/leave": facade.leaveWaitlist(me, p.get("id")); return Map.of("ok", true);
            case "notifications": {
                List<Map<String, Object>> out = new ArrayList<>();
                for (int i = data.notifications.size() - 1; i >= 0; i--) {
                    Notification n = data.notifications.get(i);
                    if (n.userId.equals(me.id)) out.add(Views.notification(n));
                }
                return out;
            }
            case "notifications/read":
                data.notifications.stream().filter(n -> n.userId.equals(me.id)).forEach(n -> n.read = true);
                return Map.of("ok", true);
            case "calendar/export": return new Raw("text/calendar", facade.exportCalendar(me), "my-reservations.ics");
            case "calendar/import": return Map.of("imported", facade.importCalendar(me, p.getOrDefault("ics", "")));
            case "calendar/events": {
                List<Map<String, Object>> out = new ArrayList<>();
                for (CalendarEvent e : data.externalEvents)
                    if (e.userId().equals(me.id)) out.add(Map.of("title", e.title(), "start", e.start(), "end", e.end()));
                return out;
            }
            case "reports": return facade.reports(me);
            case "patterns": return PatternScenarios.runAll();
            case "admin/building": facade.addBuilding(me, p.get("name")); return Map.of("ok", true);
            case "admin/building/rename": facade.renameBuilding(me, p.get("id"), p.get("name")); return Map.of("ok", true);
            case "admin/resource": {
                Resource r = facade.saveResource(me, p);
                return Views.resource(r);
            }
            case "admin/maintenance":
                return Map.of("cancelled", facade.addMaintenance(me, p.get("resourceId"), p.get("start"), p.get("end"), p.get("reason")));
            default: throw new BookingException("Unknown endpoint");
        }
    }

    private Map<String, String> params(HttpExchange ex) throws IOException {
        Map<String, String> p = new HashMap<>();
        String q = ex.getRequestURI().getRawQuery();
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        for (String s : new String[]{q == null ? "" : q, body}) {
            for (String pair : s.split("&")) {
                if (pair.isEmpty()) continue;
                int i = pair.indexOf('=');
                String k = URLDecoder.decode(i < 0 ? pair : pair.substring(0, i), StandardCharsets.UTF_8);
                String v = i < 0 ? "" : URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8);
                p.put(k, v);
            }
        }
        return p;
    }

    private void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }
}

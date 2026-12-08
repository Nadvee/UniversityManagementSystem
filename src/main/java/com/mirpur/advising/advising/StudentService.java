package com.mirpur.advising.advising;
import com.mirpur.advising.account.DashboardAssembler;
import com.mirpur.advising.account.DashboardTaskService;
import com.mirpur.advising.catalog.CachedCatalogService;
import com.mirpur.advising.catalog.CatalogService;
import com.mirpur.advising.drop.DropService;
import com.mirpur.advising.seat.SeatService;
import com.mirpur.advising.shared.security.Access;
import java.util.*;
import static com.mirpur.advising.shared.db.JdbcDatabase.*;
import static com.mirpur.advising.shared.security.FeaturePermission.ADVISING_ACCESS;
@org.springframework.stereotype.Service public class StudentService {
    private final StudentRepository db;
    private final Access access;
    private final AdvisingService advising;
    private final CachedCatalogService cache;
    private final SeatService seats;
    private final CatalogService catalog;
    private final DropService dropService;
    private final PreAdvisingService preAdvising;
    private final Map<String,DashboardAssembler> dashboards;
    private final DashboardTaskService tasks;
    public StudentService(StudentRepository db,Access access,AdvisingService advising,CachedCatalogService cache,SeatService seats,CatalogService catalog,List<DashboardAssembler> dashboards,DropService dropService,PreAdvisingService preAdvising,DashboardTaskService tasks) {
        this.db=db; this.access=access; this.advising=advising; this.cache=cache; this.seats=seats; this.catalog=catalog; this.dropService=dropService;
        this.preAdvising=preAdvising;
        this.tasks=tasks;
        this.dashboards=dashboards.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(DashboardAssembler::role,x->x));
    }
    public Map<String, Object> dashboard() {
        var user = db.dashboardUsersRecord(access.id());
        var dashboard = dashboards.get(str(user, "role")).assemble(user);
        dashboard.put("tasks", tasks.list());
        return dashboard;
    }
    public Object state() {
        access.requirePermission(ADVISING_ACCESS);
        long student=access.id();
        var state=advising.state(student);
        state.put("preAdvising",preAdvising.shortlist(student));
        return state;
    }
    public Object courses() { access.requirePermission(ADVISING_ACCESS); var window=advising.open(); return window==null?List.of():seats.merge(cache.window(number(window,"id"))); }
    public Object select(Map<String,Object> body) { access.requirePermission(ADVISING_ACCESS); return advising.select(access.id(),number(body,"sectionId")); }
    public Object confirm(Map<String,Object> body) { access.requirePermission(ADVISING_ACCESS); return advising.confirm(access.id(),number(body,"holdId")); }
    public void remove(long id) { access.requirePermission(ADVISING_ACCESS); advising.release(access.id(),id,"REMOVED"); }
    public Object routine() { return cache.routine(access.id(),db.semester()); }
    public Object rules() {
        return Map.of("rules", db.eligibleAdvisingRulesRecord(db.semester()), "band", advising.band(access.id()), "bands", advising.creditBands());
    }
    public Object eligible() { access.requirePermission(ADVISING_ACCESS); return Map.of("courses",catalog.enrolled(access.id()),"rules",db.eligibleAdvisingRulesRecord(db.semester()),"band",advising.band(access.id())); }
    public record DropRequest(List<Long> sectionIds,String reason) {}
    public Object drop(DropRequest body) { access.requirePermission(ADVISING_ACCESS); return dropService.confirm(access.id(),body.sectionIds(),body.reason()); }
}

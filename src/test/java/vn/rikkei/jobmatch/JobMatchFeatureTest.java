package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobMatchFeatureTest {

    @Autowired
    private MockMvc mvc;

    // ---- Tầng Intern (Mục 4.1): B1, B2, B3 ----

    @Test
    void b1_locTheoSkillKhongPhanBietHoaThuongVaTheoChuoiCon() throws Exception {
        // skill=java khop "Java,Spring Boot,SQL" (id 1) va "JavaScript,React,CSS" (id 2)
        mvc.perform(get("/api/jobs").param("skill", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].id", hasItem(1)))
                .andExpect(jsonPath("$.content[*].id", hasItem(2)));

        // skill=sql khop "Java,Spring Boot,SQL" (id 1) va "Python,SQL,Power BI" (id 5)
        mvc.perform(get("/api/jobs").param("skill", "sql"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].id", hasItem(1)))
                .andExpect(jsonPath("$.content[*].id", hasItem(5)));
    }

    @Test
    void b2_danhSachTinChiGomTinOpenNhungXemChiTietVanTraTinClosed() throws Exception {
        // Danh sach chi co 4 tin OPEN (khong co id 4 la CLOSED)
        mvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(4)))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(4))));

        // Xem chi tiet 1 tin CLOSED van tra 200
        mvc.perform(get("/api/jobs/4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void b3_nopHoSoVaoTinDaDongTra409JobClosed() throws Exception {
        // Tin id 4 dang CLOSED -> 409 JOB_CLOSED
        mvc.perform(post("/api/jobs/4/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"new.user@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("JOB_CLOSED"));

        // Tin OPEN van nop duoc binh thuong (201) va nop trung van tra 409 ALREADY_APPLIED
        mvc.perform(post("/api/jobs/3/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"new.user@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mvc.perform(post("/api/jobs/3/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"new.user@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_APPLIED"));
    }

    // ---- Tầng Fresher (Mục 4.2): PATCH status, GET applications theo job, GET stats ----

    @Test
    void f1_chuyenTrangThaiHoSoDungVaHiredTuDongTin() throws Exception {
        // Ho so id 1 (job 1) dang SUBMITTED -> REVIEWING
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.jobId").value(1))
                .andExpect(jsonPath("$.jobTitle").value("Thực tập sinh Java"))
                .andExpect(jsonPath("$.status").value("REVIEWING"));

        // Tin 1 van dang OPEN sau khi chuyen sang REVIEWING
        mvc.perform(get("/api/jobs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        // REVIEWING -> HIRED -> tin 1 tu chuyen sang CLOSED
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("HIRED"));

        mvc.perform(get("/api/jobs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        // SUBMITTED -> REJECTED (ho so id 3 cua job 2)
        mvc.perform(patch("/api/applications/3/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void f2_chuyenTrangThaiHoSoCacLoi400_404_409() throws Exception {
        // Gia tri status sai -> 400 VALIDATION_FAILED kem details
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("status"));

        // Body thieu status -> 400 VALIDATION_FAILED
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        // Khong co ho so -> 404 NOT_FOUND
        mvc.perform(patch("/api/applications/9999/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWING\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // Buoc chuyen sai: SUBMITTED -> HIRED (ho so 1) -> 409 INVALID_TRANSITION
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));

        // Buoc chuyen sai: REVIEWING -> SUBMITTED (ho so 2) -> 409 INVALID_TRANSITION
        mvc.perform(patch("/api/applications/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUBMITTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));

        // Sau khi HIRED (ho so 2), khong duoc chuyen tiep -> 409 INVALID_TRANSITION
        mvc.perform(patch("/api/applications/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/applications/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));
    }

    @Test
    void f3_f4_layHoSoCuaMotTinSapXepLocVaXuLyLoi() throws Exception {
        // Tin 2 co 2 ho so: id 2 (50h truoc, REVIEWING) va id 3 (10h truoc, SUBMITTED) -> appliedAt tang dan
        mvc.perform(get("/api/jobs/2/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].status").value("REVIEWING"))
                .andExpect(jsonPath("$[1].id").value(3))
                .andExpect(jsonPath("$[1].status").value("SUBMITTED"));

        // Loc theo status=SUBMITTED
        mvc.perform(get("/api/jobs/2/applications").param("status", "SUBMITTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(3));

        // Tin chua co ho so (id 3) -> 200 mang rong
        mvc.perform(get("/api/jobs/3/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // status la -> 400 BAD_REQUEST
        mvc.perform(get("/api/jobs/2/applications").param("status", "INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        // Tin khong ton tai -> 404 NOT_FOUND
        mvc.perform(get("/api/jobs/9999/applications"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void f5_thongKeTheoCapDoDu4CapDoDungThuTuVaTinhCaTinDaDong() throws Exception {
        // So lieu goc tu data.sql
        mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel", hasSize(4)))
                .andExpect(jsonPath("$.byLevel[0].level").value("INTERN"))
                .andExpect(jsonPath("$.byLevel[0].openJobs").value(1))
                .andExpect(jsonPath("$.byLevel[0].applications").value(1))
                .andExpect(jsonPath("$.byLevel[1].level").value("FRESHER"))
                .andExpect(jsonPath("$.byLevel[1].openJobs").value(2))
                .andExpect(jsonPath("$.byLevel[1].applications").value(2))
                .andExpect(jsonPath("$.byLevel[2].level").value("JUNIOR"))
                .andExpect(jsonPath("$.byLevel[2].openJobs").value(1))
                .andExpect(jsonPath("$.byLevel[2].applications").value(0))
                .andExpect(jsonPath("$.byLevel[3].level").value("MIDDLE"))
                .andExpect(jsonPath("$.byLevel[3].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[3].applications").value(0));

        // Chuyen ho so id 2 (thuoc job 2, FRESHER) -> HIRED lam job 2 dong (CLOSED)
        mvc.perform(patch("/api/applications/2/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isOk());

        // Kiem tra lai stats: FRESHER openJobs giam con 1, nhung applications van la 2 (tinh ca tin CLOSED)
        mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel[1].level").value("FRESHER"))
                .andExpect(jsonPath("$.byLevel[1].openJobs").value(1))
                .andExpect(jsonPath("$.byLevel[1].applications").value(2));
    }
}

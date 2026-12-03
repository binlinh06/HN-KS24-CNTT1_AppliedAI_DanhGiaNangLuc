# Bài làm Applied AI

Họ tên: Trần Ngọc Linh
Mã sinh viên:
Lớp:HN-KS24_CNTT04
Repository:https://github.com/binlinh06/HN-KS24-CNTT1_AppliedAI_DanhGiaNangLuc
Công cụ AI đã dùng (ví dụ ChatGPT, Gemini, Claude, Copilot):Gemini

## 1. Nhật ký dùng AI (Mục 4.4 – tối thiểu 5 dòng, mỗi dòng đủ 4 cột)

| # | Bạn hỏi / giao việc gì cho AI | AI trả lời / sinh ra gì (tóm tắt) | Bạn giữ, sửa hay bỏ – vì sao | Bạn kiểm chứng bằng cách nào (lệnh, test, kết quả) |
|---|---|---|---|---|
| 1 | Yêu cầu đọc đề thi và mã nguồn dự án để tóm tắt CSDL, API có sẵn, các ràng buộc cứng và lập kế hoạch theo từng bước nhỏ. | Tóm tắt 2 bảng `jobs`/`applications`, 3 API sẵn có, 9 ràng buộc cứng, chỉ ra nguyên nhân B1–B3 và đề xuất kế hoạch 5 bước. | Giữ kế hoạch và bổ sung thêm 4 lưu ý (dùng `@Transactional` khi đóng job ở `HIRED`, cô lập dữ liệu H2 giữa test, xử lý dấu `/` cuối `llm.base-url`, commit sau từng bước). | Đọc đối chiếu trực tiếp với đề thi và chạy `.\gradlew.bat test bootJar` baseline (`BUILD SUCCESSFUL`, `TuKiemTraTest` 2/2 pass). |
| 2 | Giao sửa 3 lỗi B1, B2, B3 tối thiểu và viết test chứng minh độc lập với `TuKiemTraTest.java`. | Sửa JPQL `JobRepository.search` (thêm `j.status = 'OPEN'` và `lower(j.skills) like lower(concat('%', :skill, '%'))`), thêm kiểm tra `JOB_CLOSED` trong `ApplicationService.apply`, tạo `JobMatchFeatureTest.java` dùng `@Transactional`. | Giữ toàn bộ vì sửa tối thiểu đúng nguyên nhân, không ảnh hưởng `GET /api/jobs/{id}` (vẫn xem được tin `CLOSED`) và có rollback H2 sau mỗi test. | Chạy `.\gradlew.bat test --rerun-tasks`: 5/5 test xanh (`TuKiemTraTest` 2/2, `JobMatchFeatureTest` 3/3). |
| 3 | Giao triển khai 3 API Mục 4.2 (`PATCH /api/applications/{id}/status`, `GET /api/jobs/{id}/applications`, `GET /api/jobs/stats`) và mở rộng bộ test JUnit 5 có cô lập dữ liệu H2. | Sinh `UpdateStatusRequest` (dùng `@NotBlank` + `@Pattern` thay vì `enum` để trả đúng `400 VALIDATION_FAILED`), `JobStatsResponse`, cập nhật Controller/Service/Repository (có `@Transactional` khi `HIRED` đóng job) và bổ sung 4 test mới vào `JobMatchFeatureTest.java`. | Giữ toàn bộ vì đúng mã lỗi `400/404/409`, `GET /api/jobs/stats` đếm đúng `applications` trên cả tin `CLOSED`, và `@Transactional` trên test đảm bảo rollback sạch dữ liệu H2 giữa các test. | Chạy `.\gradlew.bat test --rerun-tasks`: 9/9 test xanh (`TuKiemTraTest` 2/2, `JobMatchFeatureTest` 7/7). |
| 4 |  |  |  |  |
| 5 |  |  |  |  |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
|---|---|---|---|
| B1 | `src/main/java/vn/rikkei/jobmatch/job/JobRepository.java`, dòng 13–15: JPQL `search` so sánh bằng tuyệt đối `j.skills = :skill` (phân biệt hoa thường và không tìm theo chuỗi con), trong khi `skills` lưu chuỗi phân cách bởi dấu phẩy. | Đổi điều kiện lọc trong `JobRepository.search` thành `lower(j.skills) like lower(concat('%', :skill, '%'))` (dòng 15 sau khi sửa). | `JobMatchFeatureTest#b1_locTheoSkillKhongPhanBietHoaThuongVaTheoChuoiCon` (`.\gradlew.bat test`: PASS, `skill=java` trả 2 tin, `skill=sql` trả 2 tin). |
| B2 | `src/main/java/vn/rikkei/jobmatch/job/JobRepository.java`, dòng 13–15: JPQL `search` thiếu điều kiện lọc `j.status = 'OPEN'` nên trả cả tin đã đóng (`CLOSED`). | Thêm `j.status = 'OPEN'` vào mệnh đề `where` của `JobRepository.search` (dòng 13 sau khi sửa). | `JobMatchFeatureTest#b2_danhSachTinChiGomTinOpenNhungXemChiTietVanTraTinClosed` (`.\gradlew.bat test`: PASS, `GET /api/jobs` chỉ trả 4 tin `OPEN`, `GET /api/jobs/4` vẫn trả `200 CLOSED`). |
| B3 | `src/main/java/vn/rikkei/jobmatch/application/ApplicationService.java`, dòng 24–37: hàm `apply` không kiểm tra trạng thái `job.getStatus()` trước khi cho phép nộp hồ sơ. | Thêm kiểm tra `if (!"OPEN".equals(job.getStatus()))` ngay sau khi tìm `Job` (dòng 27–29) để ném `BusinessException(HttpStatus.CONFLICT, "JOB_CLOSED", ...)`. | `JobMatchFeatureTest#b3_nopHoSoVaoTinDaDongTra409JobClosed` (`.\gradlew.bat test`: PASS, `POST /api/jobs/4/applications` trả `409 JOB_CLOSED`). |

## 3. Tính năng AI POST /api/ai/match (Mục 4.3)

### Prompt hệ thống bạn dùng (dán nguyên văn)

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra

# Kế Hoạch Kiểm Thử (Test Plan) – Recipe & Meal Planner

**Phụ trách kiểm thử:** Hồ Huy Thuận (`24521735`)  
**Mục tiêu:** Bao phủ toàn bộ 7 chức năng MVP, các luồng điều hướng và tình huống ngoại lệ (nhập liệu rỗng, danh sách rỗng, mất mạng/lỗi API, tắt mở lại app) trước khi nộp đồ án Tuần 4.

---

## 1. Phạm vi kiểm thử tự động (Đã dựng sẵn ở Giai đoạn 1)

| Loại test | File | Nội dung kiểm tra |
|---|---|---|
| JVM Unit Test | `core/domain/ShoppingItemValidatorTest.kt` | Kiểm tra tên nguyên liệu rỗng/khoảng trắng, số lượng `0`/âm/không phải số, số nguyên & thập phân dấu `.` / `,` |
| JVM Unit Test | `core/data/fake/FakeRecipeRepositoryTest.kt` | Tìm kiếm theo tên/nguyên liệu, lọc danh mục/nguyên liệu, chi tiết món, lưu/bỏ lưu yêu thích, lỗi mạng & phục hồi khi thử lại |
| JVM Unit Test | `core/data/fake/FakeShoppingRepositoryTest.kt` | CRUD mục đi chợ, đánh dấu đã mua, xóa các mục đã mua, thêm hàng loạt từ công thức |
| JVM Unit Test | `feature/SkeletonViewModelsTest.kt` | Chuyển trạng thái `UiState` (`Loading` -> `Success` / `Empty` / `Error`) trên ViewModel với `StandardTestDispatcher` |
| JVM Unit Test | `core/ai/SuggestionPromptTest.kt` | Dựng prompt gửi Gemini (giới hạn độ dài, bỏ mục trống), đọc JSON trả về (bọc ```json, mảng trực tiếp, món trùng/thiếu tên, thời gian nấu), câu trả lời bị chặn hoặc bị cắt |
| JVM Unit Test | `core/ai/GeminiMealSuggestionRepositoryTest.kt` | Thiếu API key, không có dữ liệu đầu vào, nối công thức TheMealDB, lỗi mạng / HTTP 400 / 403 / 404 / 429 / 5xx chuyển thành thông báo tiếng Việt kèm loại lỗi; 429 đọc thời gian chờ từ `Retry-After` hoặc `retryDelay`, tách riêng hết lượt trong ngày |
| JVM Unit Test | `feature/SuggestViewModelTest.kt` | Trạng thái Gợi ý AI (chưa hỏi -> `Loading` -> `Success` / `Empty` / `Error` + Thử lại), bật/tắt dữ liệu Yêu thích & Đi chợ, thêm nguyên liệu thiếu vào đi chợ không bị trùng; bị giới hạn lượt gọi thì khóa nút và đếm ngược rồi mở lại |
| Compose UI Test | `navigation/AppNavGraphTest.kt` | Kiểm tra Start Destination, chuyển các tab Bottom Bar (gồm tab Gợi ý AI), ẩn Bottom Bar ở 2 màn hình con và nút Back, mở công thức từ gợi ý AI |

---

## 2. Ma trận kiểm thử thủ công & tích hợp (Thực hiện Tuần 4)

### Nhóm A – Điều hướng (Navigation)

| Mã TC | Kịch bản kiểm thử | Các bước thực hiện | Kết quả mong đợi | Trạng thái |
|---|---|---|---|---|
| `TC-NAV-01` | Khởi động ứng dụng | Mở app lần đầu | Hiển thị màn hình **Khám phá** và Bottom Bar đủ 4 tab: Khám phá, Yêu thích, Đi chợ, Gợi ý AI | ☐ |
| `TC-NAV-02` | Chuyển đổi 4 tab chính | Chạm lần lượt tab Yêu thích → Đi chợ → Gợi ý AI → Khám phá | Chuyển mượt, giữ đúng trạng thái cuộn/nhập của từng tab | ☐ |
| `TC-NAV-03` | Mở & thoát Chi tiết công thức | Tại Khám phá hoặc Yêu thích, chọn 1 món → bấm nút Back | Bottom Bar ẩn ở màn hình Chi tiết; bấm Back quay đúng màn hình trước đó và Bottom Bar hiện lại | ☐ |
| `TC-NAV-04` | Mở & thoát Thêm/Sửa đi chợ | Tại Đi chợ, bấm nút `+` hoặc nút Sửa → bấm Back | Bottom Bar ẩn ở màn hình Thêm/Sửa; bấm Back quay lại Danh sách đi chợ | ☐ |

### Nhóm B – Khám phá & Chi tiết công thức (TheMealDB API + YouTube Intent)

| Mã TC | Kịch bản kiểm thử | Các bước thực hiện | Kết quả mong đợi | Trạng thái |
|---|---|---|---|---|
| `TC-EXP-01` | Tải danh sách & tìm kiếm từ khóa | Nhập tên món/nguyên liệu (VD: `Chicken`) tại màn hình Khám phá | Hiển thị danh sách công thức khớp từ TheMealDB API | ☐ |
| `TC-EXP-02` | Lọc theo danh mục | Chọn danh mục (Seafood, Vegetarian, Dessert...) | Danh sách cập nhật đúng các món thuộc danh mục đã chọn | ☐ |
| `TC-EXP-03` | Kết quả tìm kiếm rỗng | Nhập chuỗi không tồn tại (VD: `zzzznotfound`) | Hiển thị giao diện danh sách rỗng (`EmptyState`), không bị màn hình trắng hoặc crash | ☐ |
| `TC-DET-01` | Xem chi tiết & mở video YouTube | Chọn món có `youtubeUrl` → bấm nút **Xem video** | Mở YouTube hoặc trình duyệt qua `Intent.ACTION_VIEW` | ☐ |
| `TC-DET-02` | Món không có link YouTube | Chọn món có `youtubeUrl` rỗng/null | Nút video bị ẩn hoặc vô hiệu hóa an toàn, không văng app | ☐ |

### Nhóm C – Món yêu thích & Danh sách đi chợ (Room CRUD & Validation)

| Mã TC | Kịch bản kiểm thử | Các bước thực hiện | Kết quả mong đợi | Trạng thái |
|---|---|---|---|---|
| `TC-FAV-01` | Lưu & bỏ lưu yêu thích | Bấm trái tim ở Chi tiết → mở tab Yêu thích → bấm xóa/bỏ lưu | Món xuất hiện trong Yêu thích; khi bỏ lưu thì biến mất và hiển thị EmptyState nếu hết món | ☐ |
| `TC-FAV-02` | Thêm nguyên liệu từ công thức | Tại Chi tiết công thức, bấm thêm nguyên liệu vào đi chợ → mở tab Đi chợ | Nguyên liệu của món được thêm vào Danh sách đi chợ | ☐ |
| `TC-SHP-01` | Kiểm tra đầu vào rỗng / sai | Vào Thêm mục đi chợ → để trống tên hoặc nhập số lượng `0` / `-2` / `abc` → bấm Lưu | Không cho lưu, hiển thị thông báo lỗi ngay dưới ô nhập | ☐ |
| `TC-SHP-02` | Thêm, Sửa, Đánh dấu, Xóa | Thêm mới → Sửa tên/số lượng → Tick đã mua → Xóa mục | Mọi thao tác cập nhật đúng danh sách ngay lập tức | ☐ |
| `TC-SHP-03` | Danh sách đi chợ rỗng | Xóa toàn bộ mục đi chợ | Hiển thị EmptyState kèm nút thêm mới | ☐ |

### Nhóm D – Xử lý mất mạng & Lưu trữ bền vững

| Mã TC | Kịch bản kiểm thử | Các bước thực hiện | Kết quả mong đợi | Trạng thái |
|---|---|---|---|---|
| `TC-ERR-01` | Mất mạng khi tải Khám phá | Tắt Wi-Fi/4G → mở app hoặc tìm kiếm → bật lại mạng → bấm **Thử lại** | Hiện thông báo lỗi mất mạng + nút Thử lại; khi có mạng bấm Thử lại thì tải thành công | ☐ |
| `TC-ERR-02` | Xem Món yêu thích & Đi chợ khi offline | Đã lưu sẵn món yêu thích và mục đi chợ → tắt Wi-Fi/4G → mở Yêu thích & Đi chợ | Vẫn xem đầy đủ thông tin công thức yêu thích và thêm/sửa/xóa Đi chợ bình thường | ☐ |
| `TC-PER-01` | Lưu trữ bền vững khi tắt/mở app | Lưu 1 món yêu thích và thêm 1 mục đi chợ → Force close app → mở lại app | Cả món yêu thích lẫn mục đi chợ vẫn còn nguyên dữ liệu | ☐ |

### Nhóm E – Gợi ý món bằng AI (Gemini API)

| Mã TC | Kịch bản kiểm thử | Các bước thực hiện | Kết quả mong đợi | Trạng thái |
|---|---|---|---|---|
| `TC-AI-01` | Gợi ý theo mong muốn | Mở tab **Gợi ý AI** → nhập "món nhẹ, nhiều rau" → bấm **Gợi ý món** | Hiển thị vòng tải rồi tối đa 5 món kèm lý do, nguyên liệu đã có / cần mua | ☐ |
| `TC-AI-02` | Gợi ý theo dữ liệu trong máy | Có sẵn món yêu thích và mục đi chợ → để trống ô mong muốn → bấm **Gợi ý món** | AI gợi ý món dùng nguyên liệu trong danh sách đi chợ, hợp khẩu vị món yêu thích | ☐ |
| `TC-AI-03` | Mở công thức tham khảo | Ở món có nút **Xem công thức** → bấm nút | Mở màn hình Chi tiết công thức TheMealDB, bấm Back quay lại danh sách gợi ý | ☐ |
| `TC-AI-04` | Thêm nguyên liệu thiếu vào đi chợ | Bấm **Thêm vào đi chợ** ở một món → mở tab Đi chợ | Các nguyên liệu cần mua xuất hiện; nút đổi thành **Đã thêm**, bấm lại không thêm trùng | ☐ |
| `TC-AI-05` | Chưa cấu hình API key | Xóa `GEMINI_API_KEY` trong `local.properties` → build lại → bấm **Gợi ý món** | Thẻ lỗi "Chưa cấu hình đúng Gemini" báo "Chưa cấu hình Gemini API key..." và hướng dẫn sửa `local.properties`, không có nút Thử lại, app không crash | ☐ |
| `TC-AI-06` | Mất mạng khi gợi ý | Tắt Wi-Fi/4G → bấm **Gợi ý món** → bật lại mạng → bấm **Thử lại** | Thẻ lỗi "Không có kết nối mạng"; khi có mạng bấm Thử lại thì nhận được gợi ý | ☐ |
| `TC-AI-07` | Vượt giới hạn lượt gọi mỗi phút | Bấm **Gợi ý món** liên tục nhiều lần cho tới khi Gemini trả lỗi 429 | Thẻ lỗi "Đã vượt giới hạn lượt gọi"; nút đổi thành **Thử lại sau N giây** và đếm ngược, hết giờ thì nút mở lại | ☐ |
| `TC-AI-08` | Hết lượt gọi trong ngày | Dùng key đã hết hạn mức ngày của gói miễn phí → bấm **Gợi ý món** | Thẻ lỗi "Đã hết lượt gọi miễn phí hôm nay" kèm hướng dẫn, không đếm ngược | ☐ |
| `TC-AI-09` | Tự chọn model mới nhất | Không có dòng `GEMINI_MODEL` (hoặc `GEMINI_MODEL=auto`) → bấm **Gợi ý món** | Có gợi ý, dưới danh sách hiện dòng "Gợi ý bởi model ..." với một model Gemini văn bản mới, không phải bản preview | ☐ |
| `TC-AI-10` | Tự đổi model khi bị giới hạn | Bấm **Gợi ý món** liên tục cho tới khi model đầu bị 429 | Vẫn nhận được gợi ý, dòng "Gợi ý bởi model ..." đổi sang model kế tiếp; chỉ khi cả 3 model bị giới hạn mới hiện thẻ lỗi đếm ngược | ☐ |
| `TC-AI-11` | Danh sách model tự chọn | Đặt `GEMINI_MODEL=gemini-3.6-flash,gemini-3.5-flash-lite` → build lại → bấm **Gợi ý món** | Gợi ý dùng `gemini-3.6-flash`; khi model này bị giới hạn thì chuyển sang `gemini-3.5-flash-lite`, không dùng model ngoài danh sách | ☐ |

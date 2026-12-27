# Recipe & Meal Planner – SE114 (Nhóm TrioDev)

Ứng dụng Android khám phá công thức nấu ăn từ **TheMealDB API**, lưu món ăn yêu thích xem offline, lên **kế hoạch bữa ăn theo tuần**, quản lý danh sách đi chợ và **gợi ý món bằng AI (Gemini API của Google)** bằng **Kotlin + Jetpack Compose (MVVM + Room + Retrofit)**.

## 1. Thông tin nhóm thực hiện

- **Môn học:** SE114 – Nhập môn ứng dụng di động (Lớp `SE114.R11`, Học kỳ 1)
- **Nhóm:** TrioDev

| STT | MSSV | Họ và tên | Vai trò chính |
|---|---|---|---|
| 1 | 24521735 | Hồ Huy Thuận | Khung dự án & Navigation Compose, kiến trúc MVVM & DI, kiểm thử & tài liệu báo cáo |
| 2 | 24521489 | Dương Nguyễn Phú Quý | Tích hợp TheMealDB API (Retrofit), Room Database, màn hình Chi tiết công thức & Món yêu thích |
| 3 | 24521894 | Lê Phi Trường | Màn hình Khám phá (tìm kiếm/lọc), màn hình Danh sách đi chợ & Thêm/Sửa mục đi chợ (CRUD) |

---

## 2. Yêu cầu môi trường & Hướng dẫn cài đặt

- **Android Studio:** Ladybug / Meerkat trở lên
- **JDK:** Java 17 hoặc Java 21 (Gradle `8.11.1`, AGP `8.7.3`, Kotlin `2.0.21`)
- **Android SDK:** Compile/Target SDK `35` (Android 15), Min SDK `26` (Android 8.0)

### Các bước chạy dự án lần đầu

1. Clone repository và chuyển đúng nhánh làm việc:
   ```bash
   git clone https://github.com/thuanhuy2006/SE114-NMUDDD.git
   cd SE114-NMUDDD
   ```
2. Mở thư mục `SE114-NMUDDD` bằng **Android Studio**. Android Studio sẽ tự sinh file `local.properties` trỏ tới Android SDK trên máy của bạn (file này đã được chặn trong `.gitignore`, **không commit lên Git**).
3. Nếu build bằng dòng lệnh trên Windows mà chưa mở Android Studio, tạo file `local.properties` ở thư mục gốc:
   ```properties
   sdk.dir=C:/Users/<TEN_NGUOI_DUNG>/AppData/Local/Android/Sdk
   ```
4. (Tùy chọn, để dùng tab **Gợi ý AI**) Thêm Gemini API key vào `local.properties`, xem mục 2.1.
5. Chờ **Sync Project with Gradle Files** hoàn tất rồi bấm **Run (`app`)** trên Emulator hoặc điện thoại thật.

### 2.1. Cấu hình Gemini API key cho tab Gợi ý AI

Tab **Gợi ý AI** gọi thẳng Gemini API của Google bằng API key, không qua dịch vụ trung gian.

1. Tạo API key trong [Google AI Studio](https://aistudio.google.com/apikey).
2. Mở file `local.properties` ở thư mục gốc (file này **không được commit**) và thêm:
   ```properties
   GEMINI_API_KEY=dán_key_của_bạn_vào_đây
   # Không bắt buộc, mặc định là auto
   # GEMINI_MODEL=auto
   ```
3. Bấm **Sync Project with Gradle Files** rồi build lại app. Key được đưa vào `BuildConfig.GEMINI_API_KEY` lúc build.

#### Chọn model Gemini

- **`auto` (mặc định, nên dùng):** mỗi ngày app hỏi Google danh sách model của key, bỏ các bản preview, thử nghiệm, chuyên ảnh hay giọng nói, rồi dùng **3 model văn bản mới nhất**. Khi Google ra model mới, app tự dùng mà không cần sửa `local.properties`.
- **Danh sách tự chọn:** ghi tên model cách nhau bằng dấu phẩy, theo thứ tự ưu tiên, ví dụ `GEMINI_MODEL=gemini-3.8-flash,gemini-3.6-flash`. App chỉ dùng các model này và không tự cập nhật.
- Khi model đang dùng bị giới hạn lượt gọi, app tự chuyển sang model kế tiếp. Model đó được dùng lại khi hết thời gian chờ Gemini báo. Chỉ khi cả 3 model đều bị giới hạn, màn hình mới báo lỗi và đếm ngược.
- Google không cho biết model nào có gói miễn phí, nên app học bằng cách thử: model trả lỗi hạn mức bằng 0 hoặc không tồn tại sẽ bị bỏ qua 24 giờ, và model mới kế tiếp được đưa vào.
- Dưới danh sách gợi ý có dòng **Gợi ý bởi model ...** cho biết model nào đã trả lời.

Lưu ý:
- Mỗi thành viên dùng key của riêng mình trong `local.properties`; tuyệt đối không dán key vào mã nguồn hay commit lên Git.
- Key nằm trong file APK sau khi build, nên chỉ dùng key miễn phí cho đồ án, không phát hành APK công khai với key này.
- Nếu chưa có key, app vẫn chạy bình thường; tab Gợi ý AI sẽ báo "Chưa cấu hình Gemini API key".

---

## 3. Lệnh Build & Kiểm thử

Chạy bằng PowerShell / Command Prompt tại thư mục gốc dự án (trên macOS/Linux dùng `./gradlew`):

```powershell
# Biên dịch APK debug
.\gradlew.bat assembleDebug

# Chạy toàn bộ JVM Unit Tests (không cần máy ảo)
.\gradlew.bat testDebugUnitTest

# Biên dịch APK kiểm thử giao diện Compose
.\gradlew.bat assembleDebugAndroidTest

# Chạy Compose UI Navigation Tests (cần Emulator hoặc thiết bị đã kết nối adb)
.\gradlew.bat connectedDebugAndroidTest
```

---

## 4. Phân chia Package & Quy ước Git (Tránh xung đột nhóm 3 người)

### Phân quyền thư mục mã nguồn (`com.se114.recipeandmealplanner`)

| Thành viên | Package / File phụ trách | Ghi chú |
|---|---|---|
| **Hồ Huy Thuận** | `navigation/`, `di/`, `core/ui/`, `core/model/`, `core/data/*.kt`, `core/domain/`, `core/ai/`, `feature/suggest/`, `feature/plan/`, `app/src/test/`, `app/src/androidTest/`, `README.md`, `docs/` | Khung dự án, Navigation, Shared Contracts, Gợi ý món bằng AI (Gemini), Test & Báo cáo |
| **Dương Nguyễn Phú Quý** | `core/network/`, `core/database/`, `assets/`, triển khai `RealRecipeRepository` & `RealShoppingRepository`, `feature/detail/`, `feature/favorites/` | Nối dữ liệu thật từ TheMealDB & Room, hoàn thiện Chi tiết + Yêu thích |
| **Lê Phi Trường** | `feature/explore/`, `feature/shopping/` (`ShoppingList*`, `AddEditShoppingItem*`) | Hoàn thiện Khám phá (tìm kiếm, lọc, retry) & Shopping CRUD |

### Quy ước nhánh Git

- Nhánh ổn định: `main` (chỉ merge qua Pull Request sau khi `assembleDebug` và `testDebugUnitTest` pass).
- Nhánh phát triển theo thành viên/tính năng:
  - `feature/thuan-...`
  - `feature/quy-...`
  - `feature/truong-...`

---

## 5. Nguồn dữ liệu trong `AppContainer`

App đang dùng dữ liệu thật. `DefaultAppContainer` (`di/AppContainer.kt`) gắn các implementation sau:

| Interface | Implementation | Nguồn dữ liệu |
|---|---|---|
| `RecipeRepository` | `RealRecipeRepository` | TheMealDB (Retrofit); món yêu thích lưu trong Room để xem offline |
| `ShoppingRepository` | `RealShoppingRepository` | Room Database |
| `MealPlanRepository` | `RealMealPlanRepository` | Room Database; kèm bản sao công thức nên xem được khi mất mạng |
| `MealSuggestionRepository` | `GeminiMealSuggestionRepository` | Gemini API, kèm công thức tham khảo từ TheMealDB |
| `RecipeTranslationRepository` | `CachedRecipeTranslationRepository` | Google ML Kit dịch ngay trên máy; bản dịch lưu trong Room |
| `CountryPreferences` | `DeviceCountryPreferences` | Quốc gia của SIM, mạng hoặc vùng của máy; lựa chọn lưu trong SharedPreferences |

ML Kit không cần API key và không dùng hạn mức Gemini. Lần mở app đầu tiên cần có mạng để tải gói tiếng Việt (khoảng 30MB); gói nằm trong bộ nhớ riêng của app nên gỡ app là mất theo.

`FakeRecipeRepository`, `FakeShoppingRepository`, `FakeMealPlanRepository` (`core/data/fake/`) và `FakeMealSuggestionRepository` (`core/ai/fake/`) chỉ dùng cho Unit Test và Compose UI Test, để test chạy độc lập với mạng. Khi thêm hàm mới vào interface, hãy cập nhật cả bản thật lẫn bản Fake.

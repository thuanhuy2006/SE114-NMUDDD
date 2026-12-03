# Đề Cương Báo Cáo Cuối Kỳ – SE114 (Recipe & Meal Planner)

**Nhóm:** TrioDev – **Lớp:** SE114.R11  
**Thành viên:** Hồ Huy Thuận (24521735) – Dương Nguyễn Phú Quý (24521489) – Lê Phi Trường (24521894)

---

## Cấu trúc báo cáo đề xuất & Phân công viết

### Trang bìa & Mục lục *(Thuận tổng hợp)*
- Tên đề tài: **Ứng dụng Recipe & Meal Planner**
- Danh sách thành viên, phân công tỷ lệ đóng góp, bảng từ viết tắt.

### Chương 1: Tổng quan đề tài *(Thuận phụ trách)*
1.1. Đặt vấn đề & lý do chọn đề tài  
1.2. Mục tiêu và đối tượng sử dụng  
1.3. Phạm vi chức năng (7 chức năng MVP & tính năng mở rộng nếu có)  
1.4. Công nghệ sử dụng (Kotlin, Jetpack Compose Material 3, Navigation Compose Type-Safe, Retrofit + Gson, Room Database + KSP, Coroutines/Flow, Coil, JUnit/Compose UI Test)

### Chương 2: Phân tích & Thiết kế hệ thống *(Thuận chủ trì khung kiến trúc, Quý & Trường bổ sung chi tiết phân hệ)*
2.1. Sơ đồ luồng người dùng & biểu đồ điều hướng 5 màn hình (`Explore`, `RecipeDetail`, `Favorites`, `ShoppingList`, `AddEditShoppingItem`) *(Thuận)*  
2.2. Kiến trúc MVVM & Manual DI (`AppContainer`, `UiState`, Repository Pattern) *(Thuận)*  
2.3. Thiết kế API tích hợp TheMealDB (Endpoint tìm kiếm, lọc nguyên liệu, lọc danh mục, chi tiết món) *(Quý)*  
2.4. Thiết kế cơ sở dữ liệu cục bộ Room (`FavoriteRecipeEntity`, `ShoppingItemEntity`, DAO) *(Quý)*

### Chương 3: Triển khai ứng dụng *(Mỗi thành viên viết phần mình làm)*
3.1. Khung dự án, Theme Material 3 & Navigation Compose *(Thuận)*  
3.2. Tích hợp Retrofit, Room Database & màn hình Chi tiết công thức + Món yêu thích *(Quý)*  
3.3. Màn hình Khám phá (tìm kiếm/lọc) & luồng Danh sách đi chợ CRUD + kiểm tra đầu vào *(Trường)*  
3.4. Chụp ảnh màn hình thực tế trên Emulator/thiết bị cho cả 5 màn hình & trạng thái Loading/Empty/Error.

### Chương 4: Kiểm thử & Đánh giá *(Thuận phụ trách)*
4.1. Kiểm thử đơn vị (JVM Unit Test: `ShoppingItemValidatorTest`, Repository, ViewModel)  
4.2. Kiểm thử giao diện điều hướng (Compose UI Test `AppNavGraphTest`)  
4.3. Bảng kết quả thực thi kịch bản kiểm thử toàn diện theo `docs/TEST_PLAN.md` (kèm minh chứng test mất mạng, tắt/mở app, validation)

### Chương 5: Kết luận & Hướng phát triển *(Thuận tổng hợp cùng nhóm)*
5.1. Kết quả đạt được so với đề cương ban đầu  
5.2. Hạn chế còn tồn tại  
5.3. Hướng phát triển (tích hợp Gemini Developer API gợi ý thực đơn, Meal Planner theo tuần, chia sẻ danh sách đi chợ)

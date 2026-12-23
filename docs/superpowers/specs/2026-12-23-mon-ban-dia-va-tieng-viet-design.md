# Thiết kế: ưu tiên món bản địa và chi tiết món bằng tiếng Việt

Ngày: 2026-12-23. Trạng thái: hướng làm đã được chủ dự án duyệt trong trao đổi.

## Mục đích
- Người dùng ưu tiên nấu món bản địa, vì nguyên liệu và cách nấu quen thuộc hơn.
- Người Việt đọc được toàn bộ công thức, kể cả cách chế biến.
- Không dùng hạn mức Gemini cho việc dịch, để dành cho Gợi ý AI.

## Phần 1: Món bản địa
**Khám phá**
- Mặc định hiện món của quốc gia người dùng: lấy từ mạng/SIM, không có thì theo vùng của điện thoại.
- Nút chọn quốc gia mở danh sách có ô tìm kiếm; đầu danh sách là "Tất cả quốc gia". App nhớ lựa chọn.
- Món tiêu biểu chọn sẵn đứng đầu; nước chưa có danh sách chọn sẵn giữ thứ tự của TheMealDB.
  TheMealDB không có số liệu phổ biến, nên giao diện không ghi là "phổ biến nhất".
- Danh mục lọc trong quốc gia đang chọn. Ô tìm kiếm tìm mọi quốc gia.
- Quốc gia chưa có món: báo rõ và cho chuyển sang "Tất cả quốc gia".

**Gợi ý AI**: thêm quốc gia của người dùng vào prompt và yêu cầu ưu tiên món bản địa, trừ khi mong muốn người dùng nhập nói khác.

## Phần 2: Chi tiết bằng tiếng Việt
- Hiện bản gốc trước, dịch xong thì đổi sang tiếng Việt; có nút chuyển qua lại với bản gốc.
- Tên gốc luôn là tiêu đề chính, nghĩa tiếng Việt ghi nhỏ bên dưới. ML Kit không nhận ra tên riêng nên không thay tên món.
- Riêng món Việt Nam: tên tiếng Việt (nhóm đặt sẵn trong `VietnameseDishNames`) là tiêu đề ở mọi màn hình, tên gốc ghi
  nhỏ bên dưới ở Chi tiết; tìm được bằng tên Việt, có dấu hoặc không dấu.
- Đơn vị và nguyên liệu thông dụng dùng bảng từ soạn sẵn; phần còn lại để ML Kit dịch. Số lượng không đổi.
- Bản dịch lưu trong Room, mỗi món dịch một lần. Bản gốc thay đổi thì dịch lại.
- Bộ dịch đi cùng ứng dụng: mở app lần đầu là tự tải gói ngôn ngữ (khoảng 30MB, kể cả bằng dữ liệu di động),
  gỡ app là gói bị xóa theo vì nằm trong bộ nhớ riêng của app. ML Kit không cho đóng gói sẵn gói này vào APK.
- Trước khi dịch, thuật ngữ nấu ăn tiếng Anh được viết lại cho dễ dịch ("stock" → "broth"), sau đó sửa các từ
  hay sai. Câu nào dịch xong bị lệch con số thì giữ nguyên tiếng Anh, để không làm sai định lượng.
- Dịch lỗi thì vẫn đọc được bản gốc và có nút thử lại.
- Thêm vào Đi chợ dùng tên nguyên liệu theo ngôn ngữ đang xem. Yêu thích lưu bản gốc; bản dịch đã lưu vẫn dùng được khi mất mạng.
- Ghi nguồn dịch theo yêu cầu của Google.

## Ràng buộc
- Nâng phiên bản Room bằng migration thật, không để `fallbackToDestructiveMigration` xóa Yêu thích và Đi chợ.
- Unit test không phụ thuộc mạng hay ML Kit.

## Ngoài phạm vi
- Dịch tên món trong danh sách, dịch từ khóa tìm kiếm, thay nguồn dữ liệu TheMealDB.

## Các cách đã cân nhắc cho phần dịch
| Cách | Được | Mất |
|---|---|---|
| **ML Kit trên máy (đã chọn)** | Không hạn mức, không cần key, dùng được khi mất mạng | Tải 30MB, câu dịch đôi chỗ cứng |
| Google Cloud Translation | Chất lượng cao hơn | Cần key và tài khoản thanh toán; key nằm trong app có thể bị lấy |
| Gemini | Câu tự nhiên | Dùng chung hạn mức miễn phí với Gợi ý AI |

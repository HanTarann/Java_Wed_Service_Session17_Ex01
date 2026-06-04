# BÁO CÁO PHÂN TÍCH LOGIC: LỖI XÁC THỰC JWT TRÊN HỆ THỐNG ĐẶT VÉ RẠP PHIM

## 1. Hiện tượng lỗi khi vận hành hệ thống
Khi chương trình MovieTicketJwtExample được khởi chạy, hệ thống không thể xác thực mã token của người dùng. Luồng xử lý lập tức rơi vào khối lệnh ngoại lệ catch và in ra thông báo lỗi chi tiết trên màn hình Console:
Invalid JWT: JWT signature does not match locally computed signature. JSON Web Tokens should not be trusted unless they can be verified.

---

## 2. Nguyên nhân cốt lõi (Root Cause)
Lỗi trên xảy ra do sự bất đối xứng giữa Khóa ký (Signing Key) được dùng trong quá trình đóng gói tạo token và Khóa xác minh (Verification Key) được dùng trong quá trình giải mã kiểm tra token.

- Giai đoạn tạo Token (Sign/Compact): Hệ thống sử dụng đối tượng khóa key được khởi tạo ngẫu nhiên trong bộ nhớ RAM từ câu lệnh:
  Key key = Keys.secretKeyFor(SignatureAlgorithm.HS256);

- Giai đoạn giải mã Token (Parse/Verify): Thay vì sử dụng lại đúng chiếc chìa khóa key ban đầu, mã nguồn lỗi lại gọi lại hàm sinh khóa để tạo ra một đối tượng khóa hoàn toàn mới mang tên differentKey:
  Key differentKey = Keys.secretKeyFor(SignatureAlgorithm.HS256);

Lưu ý kỹ thuật: Phương thức Keys.secretKeyFor() của thư viện JJWT hoạt động theo cơ chế sinh chuỗi Byte ngẫu nhiên bảo mật cao (Secure Random). Do đó, mảng byte lõi của key và differentKey hoàn toàn khác biệt nhau về mặt giá trị dữ liệu, biến chúng thành hai chiếc chìa khóa hoàn toàn độc lập và không liên quan đến nhau.

---

## 3. Mối liên quan đến quy trình tạo và xác minh JWT

Cơ chế bảo mật bằng chữ ký số đối xứng (HMAC) hoạt động nghiêm ngặt dựa trên nguyên tắc bắt buộc: "Dùng chính xác chiếc chìa khóa nào để đóng gói ký mã hóa dữ liệu, thì bắt buộc phải dùng đúng chiếc chìa khóa đó để giải mã kiểm tra tính toàn vẹn".

### Quy trình Ký mã hóa (Token Generation)
Chữ ký số (Signature - Phần phân đoạn thứ 3 của chuỗi ký tự JWT) được tạo thành bằng cách lấy chuỗi liên kết dạng mã hóa Base64 của phần Header (Thuật toán mã hóa) + Payload (Dữ liệu người dùng như userId, roles). Sau đó, thư viện thực hiện băm mật mã học kết hợp trực tiếp với cấu trúc nội hàm của chiếc chìa khóa bí mật key ban đầu để sinh ra chữ ký.

### Quy trình Xác minh (Token Verification)
Khi người dùng gửi chuỗi JWT lên hệ thống để thực hiện các giao dịch tiếp theo như chọn ghế ngồi hay đặt vé xem phim, trình phân tích JJWT Parser sẽ thực hiện:
1. Tách chuỗi để lấy ra nội dung nguyên bản của phần Header và Payload.
2. Sử dụng chiếc chìa khóa được thiết lập trong hàm .setSigningKey() (trong đoạn code lỗi ban đầu là differentKey) để tự thực hiện băm và tính toán ra một chữ ký số nghiệm thu cục bộ tại chỗ.
3. Tiến hành so sánh đối chiếu chữ ký số vừa tự tính toán này với chữ ký số gốc đính kèm ở phân đoạn cuối cùng của chuỗi token được gửi lên.

Kết luận lỗi: Do chữ ký số tự tính toán từ differentKey không thể trùng khớp với chữ ký số gốc được ký bằng key ban đầu, hệ thống bảo mật lập tức nhận diện mã token này là bất hợp pháp, không an toàn hoặc đã bị chỉnh sửa dữ liệu trên đường truyền. Trình phân tích lập tức ngăn chặn quyền truy cập, từ chối trích xuất thông tin định danh và ném ra ngoại lệ để bảo vệ an toàn cho hệ thống rạp phim.

---

## 4. Bảng đối chiếu Logic hệ thống

| Đặc tính | Giai đoạn tạo Token | Giai đoạn xác minh gốc (Bị lỗi) | Giai đoạn xác minh đã sửa |
| :--- | :--- | :--- | :--- |
| Đối tượng khóa sử dụng | key | differentKey | key |
| Nguồn gốc khóa | Khởi tạo ngẫu nhiên lần 1 | Khởi tạo ngẫu nhiên lần 2 | Tái sử dụng lại khóa lần 1 |
| Giá trị mảng Byte | [Byte_Array_A] | [Byte_Array_B] (Khác A) | [Byte_Array_A] |
| Trạng thái chữ ký đối chiếu | Sinh ra Chữ ký gốc | Tự tính lại bằng Khóa B (Không khớp) | Tự tính lại bằng Khóa A (Trùng khớp) |
| Kết quả xử lý | Xuất chuỗi JWT thành công | Thất bại (Ném ngoại lệ Signature) | Thành công (Trích xuất Claims) |

---

## 5. Phân tích mở rộng theo Quy tắc nghiệp vụ rạp phim

Hệ thống đặt vé yêu cầu rất nghiêm ngặt về phân quyền (roles) và thời gian hiệu lực (expiration). Việc bảo mật JWT giúp ngăn chặn các rủi ro bảo mật nghiêm trọng sau:

### Tấn công giả mạo dữ liệu (Data Tampering)
- Kịch bản: Nếu kẻ tấn công cố tình thay đổi thông tin trong Payload (ví dụ: sửa roles từ USER thành ADMIN để chiếm quyền hệ thống hoặc đổi userId thành tài khoản khác để trộm vé).
- Cơ chế ngăn chặn: Khi kẻ tấn công thay đổi Payload, chữ ký gốc ở phần 3 sẽ không còn tương thích với Payload mới. Khi hệ thống giải mã bằng đúng key mật mã bí mật, trình xác minh tính toán lại chữ ký và đối chiếu thấy lệch, lập tức hủy giao dịch chọn ghế/đặt vé.

### Tấn công phát lại (Replay Attack)
- Kịch bản: Một token cũ của người dùng bị kẻ xấu đánh cắp và cố tình gửi lại liên tục lên hệ thống rạp phim sau đó nhiều ngày để truy cập lịch sử đặt vé hoặc thực hiện các hành vi trục lợi.
- Cơ chế ngăn chặn: Trong quy tắc nghiệp vụ, token chỉ cấu hình hiệu lực trong 1 giờ thông qua đoạn mã:
  Date expiration = new Date(now.getTime() + 3600 * 1000);
  Khi giải mã thành công bằng đúng key, thư viện JJWT sẽ tự động kiểm tra claim exp (Expiration Time). Nếu thời gian hiện tại của hệ thống vượt quá thời gian hết hạn ghi trên token, thư viện sẽ ném ra ngoại lệ ExpiredJwtException, làm chiếc vé điện tử này mất hoàn toàn giá trị sử dụng.
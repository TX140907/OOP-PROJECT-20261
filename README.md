# SANBAKA GAME — TUẦN THI CỦA SVBK

## Tải & Chơi ngay (Windows)

Tải bản đóng gói sẵn để chơi ngay mà **không cần cài đặt Java hay IDE**:

1. Mở trang **[Releases mới nhất](https://github.com/TX140907/OOP-PROJECT-20261/releases/latest)** *(hoặc xem tại [Releases](https://github.com/TX140907/OOP-PROJECT-20261/releases))*.
2. Tải về tệp **`Sanbaka-Windows.zip`** trong mục **Assets**.
3. Giải nén toàn bộ thư mục **`Sanbaka`** và nhấp đúp **`Sanbaka.exe`** để chơi.

> *Lưu ý:* Tiến trình chơi (`.sanbaka_svbk_progress.properties`) được lưu tự động ngay trong thư mục `Sanbaka`.

---

## Giới thiệu tổng quan

**Sanbaka Game — Tuần thi của SVBK** là trò chơi 2D kết hợp cốt truyện (*Story Runner*) và điều khiển phương tiện vượt chướng ngại vật, phát triển bằng **Java Swing & Java 2D Graphics** cho đồ án môn học **Lập trình Hướng đối tượng (OOP)**.

Người chơi vào vai một sinh viên Bách Khoa vượt qua **5 ngày thi học kỳ** với thời tiết và thử thách thay đổi từng ngày để đến giảng đường C1 đúng giờ:

* **Ngày 1 (Trời đẹp):** Lái xe máy trên phố, làm quen cách điều khiển và né tránh xe cộ, người qua đường.
* **Ngày 2 (Mưa lớn, phố ngập):** Chuyển sang chèo xuồng máy vượt dòng nước ngập và né cá mập săn mồi.
* **Ngày 3 (Trời rét, băng giá):** Đối mặt mặt đường trơn trượt và gió mùa đóng băng; nhặt **Trà gừng** để giữ ấm và hồi phục.
* **Ngày 4 (Nắng nóng gay gắt):** Nhịp độ nhanh hơn, thanh năng lượng cạn liên tục; thu thập **Tia năng lượng** và **Khiên bảo vệ** để trụ vững.
* **Ngày 5 (Ngày thi cuối):**
  * *Chặng 1:* Di chuyển bằng xe máy và gặp cảnh tắc đường kẹt cứng.
  * *Chặng 2:* Di chuyển bằng trực thăng khẩn cấp, né đàn chim và bắn tên lửa hạ **Trùm Cuối** trên không.
  * *Kết thúc:* Tùy theo quá trình chơi sẽ mở ra **Happy Ending (HE)**, **Bad Ending (BE)** hoặc **Secret Ending (SE)** ẩn kèm minigame đặc biệt.

---

## Điều khiển trong game

| Phím | Chức năng |
| :--- | :--- |
| **Chuột trái** | Chọn các nút trên Menu (Vào chơi, Chọn cảnh, Hướng dẫn, Âm lượng) |
| **Space / Enter** | Qua câu thoại (bấm lần 1 để hiện hết chữ, lần 2 để chuyển tiếp) |
| **A / D** hoặc **← / →** | Đánh lái sang trái / phải |
| **W / S** hoặc **↑ / ↓** | Tăng tốc / giảm tốc (chặng trực thăng: bay lên / xuống) |
| **E** | Bắn tên lửa (chặng trực thăng Ngày 5) |
| **Esc / P** | Tạm dừng trò chơi (Pause) |

---

## Chạy từ mã nguồn (Dành cho lập trình viên)

* Chạy trực tiếp bằng Windows: nhấp đúp [`run.cmd`](run.cmd) hoặc chạy `.\run.ps1` trong PowerShell.
* Chỉ biên dịch kiểm tra: `.\run.ps1 -BuildOnly`

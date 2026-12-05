# Inventory board test

A tiny web app to check your ESP32-S3 board can talk to a server over WiFi.

## 1. Start the web app (on your computer)
1. Install Python 3 from python.org if you don't have it.
2. In a terminal, go to this folder and run: `python3 server.py`
3. Open http://localhost:8000. You'll see the stock table (Tea, Sugar). Try +1 / -1 and "Add item".
4. Find your computer's IP: Windows `ipconfig` (IPv4 Address), Mac `ipconfig getifaddr en0`.

## 2. Flash the board (Arduino IDE)
1. Install Arduino IDE 2 from arduino.cc.
2. File > Preferences > "Additional boards manager URLs", add:
   `https://espressif.github.io/arduino-esp32/package_esp32_index.json`
3. Tools > Board > Boards Manager, search **esp32** (by Espressif), Install.
4. Open `board_test/board_test.ino`. Fill in your WiFi name, password and the computer IP from step 1.4.
5. Plug in the board by USB-C. Tools > Board > **ESP32S3 Dev Module**; Tools > USB CDC On Boot > **Enabled**; Tools > Port > pick the new port.
6. Click Upload (arrow). If it won't connect, hold BOOT, tap RESET, release BOOT, upload again.
7. Tools > Serial Monitor at 115200 baud.

## 3. Check it works
- Serial Monitor prints "Connected" and then the stock list every 5 seconds.
- The web page shows **Board ONLINE**. Change a quantity on the page and the board prints the new number.
- Board and computer must be on the same WiFi (2.4 GHz).

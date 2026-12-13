# FT-J2ME preview

The Java ME library contains a small MIDP 2.0 / CLDC 1.1 Canvas with a heading,
text fields, integer sliders, buttons and a status line. It uses system fonts,
native TextBox editing, keypad navigation and touch. Only the Paperang demo
uses networking. The phone talks to the desktop relay over HTTP, and CP1 on
the computer handles rasterization and the printer connection.

## Try FT Paperang

1. Install FT-CP1.jar on a phone or open FT-CP1.jad in MicroEmulator.
   Keep the JAD and JAR together. The unsigned MIDlet needs HTTP permission.
2. Build or locate [CP1](https://github.com/aridlin/cp1)'s cp1-print executable.
   With Python 3.9+ run the relay from this directory. The default saves
   preview.cp1bits in the current directory and replaces it on each success.

   ```sh
   python3 demo/relay.py --cp1 /path/to/cp1-print
   ```

3. In a desktop emulator use 127.0.0.1:8765. For a separate phone add
   `--bind 192.168.1.20` to the relay command, substituting the computer's
   actual LAN IP. Enter that IP and port in CP1 host. Use a trusted private
   network only. HTTP carries the pairing code and text in clear. Keep the
   relay off the public internet and stop it with Ctrl+C after use.
4. Enter the eight-digit code printed by the relay. Up/down moves between rows,
   left/right sets stars and Select opens a field or sends the review.
   On touch devices swipe over a text row to scroll. The file is raw printer
   data. “Preview saved” confirms a successful local render.
5. For live printing restart the relay with a Bluetooth-enabled CP1 build and
   `--printer AA:BB:CC:DD:EE:FF` using the paired printer's address.
   Enter the new pairing code. Each Send now requests a real print.
   A successful response means CP1 exited successfully. If the connection
   drops check the printer before sending again.

## Build and test

On Linux with a JDK (tested with 21), curl and sha256sum, run `./build.sh`.
It downloads checksum-pinned MicroEmulator API jars, ECJ and ProGuard into
build/tools. Set FT_ME_TOOLS to an existing cache for an offline build.
ProGuard preverifies the classes for CLDC. Outputs live in build/.
Run `python3 -B tests/check.py /path/to/cp1-print` to check packaging,
request validation and output against the local CP1 renderer without printing.

For your own MIDlet, include src/dev/ft/FtScreen.java or merge the classes
from ft-j2me.jar into your suite before preverification. Extend FtScreen,
pass Display, title and row capacity to super, and create input, slider and
button rows once in the constructor. Override clicked(Row) and optionally
changed(Row). Read text() and number() on the UI thread. Use Display.callSerially
for worker results. See demo/Review.java. Keep labels short for narrow screens.
This is a Java API with a fixed set of rows. It does not execute C++ ft.hpp code.

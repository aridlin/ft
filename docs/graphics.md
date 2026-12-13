# Custom graphics and desktop overlays

FT exposes the graphical building blocks used by launcher interfaces such as Kalwer
and recording HUDs such as VCTTS. These are reusable drawing/window primitives;
search engines, shell sessions, games, audio, notes and other app logic stay in the
application.

## Build and run

```sh
c++ examples/ft_graphics.cpp -o build/ft_graphics -std=c++17 \
  $(pkg-config --cflags --libs cairo x11) -pthread
./build/ft_graphics
```

Linux uses GLX automatically when OpenGL development headers, `libGL.so.1`,
a compatible 32-bit alpha visual and a shader-capable context are available.
GL functions load at runtime, so existing build commands do not need `-lGL`.
On glibc older than 2.34, add `-ldl`. `FTUI_DISABLE_GPU_DITHER` excludes GL entirely;
`FTUI_GPU=0` selects Cairo at runtime. Query `ft::graphics_info()`;
`gpu_dither` identifies the shader path, while `renderer` distinguishes actual
hardware from a software implementation such as llvmpipe.

A compositor is required to see through an alpha window. Linux currently uses
X11/XWayland; there is no native Wayland layer-shell backend, exclusive-fullscreen
overlay guarantee, or compositor-independent stacking guarantee.

## Custom drawing

Inside `begin()`/`end()`, `canvas(id, height, callback)` allocates a normal layout
item and clips drawing to it. The callback receives a `Canvas`, its bounds and a
`FrameInput` snapshot. Coordinates are window-local logical pixels, including the
item's origin. Drawing methods include rounded fills/strokes, circles, lines,
text, text measurement, clipped scopes and premultiplied BGRA pixel frames.
`paint(callback)` uses absolute window coordinates and respects the current
widget/content clip. For a fully custom window, set the style's window padding
to zero and draw from that callback.

```cpp
ft::canvas("preview", 100, [](ft::Canvas& c, ft::Rect r, const ft::FrameInput& in) {
    c.fill(r, {.06f,.07f,.10f,.9f}, 18);
    c.text("Custom preview", {r.x+20,r.y+10,r.w-40,32}, {1,1,1,1}, {22,true});
    if (in.pressed) { /* application-owned hit testing */ }
});
```

`TextStyle` controls size, weight, family, alignment and ellipsis. Windows uses
DirectWrite. Linux uses the existing Cairo font backend; complex shaping can use
Pango through `Canvas::native_context()` (`cairo_t*`). The Windows native context
is an `ID2D1RenderTarget*`. The caller must restore native drawing state.
`pixels()` takes premultiplied BGRA8 data with an explicit stride, permitting
software game frames and externally rendered sprites without changing FT.

`FrameInput` exposes mouse press/release/hold, wheel, text, arrows, Enter/Escape,
Page Up/Down, Home/End, Ctrl/Shift/Alt, focus and elapsed frame seconds. For animated
panels or sprites, update application-owned state with `delta_seconds` and call
`request_redraw()` while animation is active. There is no forced opening animation
or dither warm-up delay.

## Launcher result rows

`ResultRow` holds a stable application ID, title, subtitle, optional image,
badge, pinned styling and enabled state. `ResultListState` holds source selection
and scroll position; applications own ranking, favourites and retention.
`result_list()` returns the activated source index, or `-1`.

Keyboard navigation skips disabled rows. `select_on_hover` enables launcher-style
hover selection. Mouse wheel, arrow keys, Page Up/Down,
Home/End and Enter work over a scrollable list. `visible_rows` controls interactive
rows; `preview_rows` adds dimmed, non-clickable rows below them. Disable
`ResultListOptions::keyboard` when a text editor needs the same navigation keys.
Images loaded through `ft::load_image()` can be supplied as `ResultRow::icon`.
TUI and web use a basic listbox fallback, without the GUI layout/preview effect.

## Window dithering

The graphics demo starts with a halftone background. Switch between Opaque,
Bayer and Halftone, change coverage and motif size, or uncheck **Background only**
to see the mask affect text and controls too. In other native apps, enter
`:dither`, `:op80` and `:ds8` one at a time. Use `:opaque` to turn it off.

After creating a native window, select the transparency mode and pattern separately.

```cpp
ft::set_window_transparency(ft::WindowTransparency::BayerDither);
ft::DitherStyle dots;
dots.pattern = ft::DitherPattern::Halftone; // or Bayer
dots.background_only = true; // Leave widgets intact.
ft::set_dither_style(dots);
ft::set_dither_size(8);
ft::set_window_opacity(.8f);
```

By default the mask covers the finished window. Retained pixels keep their
colors and alpha. The others become transparent. Primary window opacity ranges
from 0.2 to 1.0. A fully covered window has no holes. `top` and `bottom` multiply
coverage along a vertical gradient. `reveal` sets the visible fraction from the
top. All three default to 1. Set them in `dots` before calling `set_dither_style`.

Halftone fills pixels from the center of each 4–32 pixel cell outward. Bayer
uses a 4×4 matrix with 16 steps, so the motif rounds to a multiple of four.
For example, 80% coverage retains 13 of 16 Bayer positions. The threshold
table is cached until the pattern or effective motif size changes.

On Linux, Cairo draws the UI. GLX uploads the frame and applies the mask in a
fragment shader without reading back pixels. With GLX off, Cairo applies the
same thresholds in an ARGB buffer. Both need an alpha visual and a compositor
for desktop transparency. Without a 32-bit visual, FT requests uniform window
opacity. Windows primary windows use a cached Direct2D mask and a layered
window color key. Avoid exact RGB `#01fe02` in dither mode on Windows, since
it becomes transparent. Clicks can pass through keyed pixels.

`BackdropEffect::BayerDither` adds decorative grain to popups independently of
window transparency.

## Independent desktop HUDs

`ft::Overlay` owns an independent native window. It works without a primary FT
window and multiple overlays can coexist without a modal child-window loop.
Defaults are borderless, topmost, absent from the taskbar, click-through and
non-activating. The active app keeps keyboard focus. The overlay does not capture
or synthesize global keyboard input; the application supplies its preview text.

```cpp
ft::Overlay hud;
ft::OverlayConfig config;
config.anchor = ft::OverlayAnchor::TopCenter;
if (!hud.create(config)) { /* handle unavailable alpha/shape support */ }
hud.poll_input();
hud.render([](ft::Canvas& c, ft::Rect r) {
    c.fill({0,0,r.w,r.h}, {.067f,.075f,.094f,.86f}, 18);
    ft::status_pill(c, {20,18,100,24}, "VOICE TTS", {.33f,.46f,1,1}, {1,1,1,1});
    c.text("Recording", {134,18,180,24}, {.64f,.99f,.8f,1}, {14,true});
    c.text("Start typing…", {20,54,r.w-40,52}, {1,1,1,1}, {22});
});
// On the next application state change: hud.render(...), hud.hide(), or hud.close().
```

Anchors cover seven work-area positions, with DPI scaling, margins and width
clamping. Windows follows the foreground app's monitor; Linux follows the pointer's
monitor via Xinerama and intersects the desktop work area when available.
`set_position()` overrides anchoring. `poll_input()` nonblockingly processes only
the overlay's own events; render it again after expose or application changes.
Set `window.click_through=false` to build an interactive canvas HUD. Use the normal
FT window for a full text editor; the overlay event snapshot is intended for
simple pointer/button/navigation handling, not IME text entry.

`status_pill()` and `waveform()` provide common recording/caption visuals.
`hide()`, `close()` and `visible()` control lifecycle; destruction closes the
window. Every overlay has its own transparency settings and graphics status.
`set_transparency()` changes coverage without rebuilding the window. Linux GLX,
Linux Cairo and Windows overlays support both patterns, gradient and reveal.
An overlay supplies its own drawing, so the mask always covers the entire
overlay. Windows uses per-pixel alpha through `UpdateLayeredWindow`.

Primary windows also expose `set_window_options()`, `set_window_position()`,
`set_window_visible()` and `native_window()`. All graphics/window APIs run on the
owning UI thread. Always check creation/window-option results: click-through
requires XShape support on Linux. Stacking and activation hints remain subject to
the window manager. TUI/web canvas/window helpers return unavailable; overlays
are explicitly local desktop objects and must not be created for remote web users.

## Validation

`tests/graphics.cpp` covers primitive drawing/clipping, Unicode layout fixtures,
result activation/disabled rows/previews, shader alpha, texture reuse,
independent overlays, repeated cleanup and parent/child renderer restoration.
Run from the repository root:

```sh
c++ tests/graphics.cpp -o build/test-graphics -std=c++17 \
  $(pkg-config --cflags --libs cairo x11) -pthread
./build/test-graphics                  # headless drawing and row behavior
xvfb-run -a ./build/test-graphics --gpu # GLX integration (usually software GL)
./build/test-graphics --gpu            # local desktop hardware renderer
FTUI_GPU=0 xvfb-run -a ./build/test-graphics --cpu
```

`tests/window_dither.cpp` also samples the presented X11 window and overlay.
It checks both patterns, background isolation, gradient, reveal and switching
back to opaque. Run with a 32-bit alpha visual.

```sh
c++ tests/window_dither.cpp -o build/window_dither -std=c++17 \
  $(pkg-config --cflags --libs cairo x11) -pthread
./build/window_dither
xvfb-run -a ./build/window_dither --gpu
FTUI_GPU=0 xvfb-run -a ./build/window_dither --cpu
```

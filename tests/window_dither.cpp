#define FT_IMPLEMENTATION
#include "../ft.hpp"
#include <cassert>

// Read the X11 window after presentation, not the Cairo input or GL back buffer.
#ifndef _WIN32
static int solid_pixels(Display* display,Window window,int y,int height) {
    XSync(display,False);
    auto* frame=XGetImage(display,window,16,y,256,height,AllPlanes,ZPixmap);
    assert(frame && frame->depth==32);
    int solid=0;
    for (int row=0;row<height;++row) for (int x=0;x<256;++x) {
        auto pixel=XGetPixel(frame,x,row);
        assert(pixel==0 || pixel==0xffff0000UL);
        solid+=pixel!=0;
    }
    XDestroyImage(frame);
    return solid;
}
static void check_window(bool shader) {
    ft::Config cfg;cfg.mode=ft::Mode::Gui;cfg.width=288;cfg.height=192;cfg.fps_limit=0;
    assert(ft::create_window(cfg));
    assert(ft::graphics_info().gpu_dither==shader);
    auto style=ft::one_dark_style();style.background={1,0,0,1};style.rounding=0;style.window_padding=0;
    ft::set_style(style);
    auto& p=ftui::internal::g_platform;
    auto frame=[] {
        ft::request_redraw();assert(ft::pump());ft::begin();
        ft::canvas("red",180,[](ft::Canvas& c,ft::Rect r,const ft::FrameInput&){c.fill(r,{1,0,0,1});});
        ft::end();
    };
    constexpr int area=256*160;
    auto count=[&]{return solid_pixels(p.display,p.window,16,160);};
    frame();assert(count()==area);
    ft::set_window_transparency(ft::WindowTransparency::BayerDither);
    ft::DitherStyle dots;
    for(auto pattern:{ft::DitherPattern::Bayer,ft::DitherPattern::Halftone}) {
        dots.pattern=pattern;
        ft::set_dither_style(dots);
        for (auto v:{.5f,.8f,.96f,1.f,.5f}) {
            ft::set_window_opacity(v);frame();
            int actual=count();
            assert(actual==area*int(v*16+.5f)/16);
        }
    }
    ft::set_dither_size(7);ft::set_window_opacity(1);
    dots.top=1;dots.bottom=0;ft::set_dither_style(dots);frame();
    assert(solid_pixels(p.display,p.window,16,64)>solid_pixels(p.display,p.window,112,64));
    dots.reveal=0;ft::set_dither_style(dots);frame();assert(count()==0);
    // Identical colors in the canvas and background must remain distinct.
    dots.background_only=true;ft::set_dither_style(dots);frame();
    assert(count()==area);
    assert(solid_pixels(p.display,p.window,182,8)==0);
    dots.reveal=1;dots.bottom=1;ft::set_window_opacity(.5f);ft::set_dither_size(4);
    ft::set_dither_style(dots);frame();
    assert(count()==area);
    assert(solid_pixels(p.display,p.window,182,8)==256*4);
    dots.background_only=false;dots.reveal=0;ft::set_dither_style(dots);
    ft::set_window_transparency(ft::WindowTransparency::Opaque);frame();assert(count()==area);
    ft::Overlay hud;
    ft::OverlayConfig config;config.width=288;config.height=192;config.margin=20;
    config.transparency=ft::WindowTransparency::BayerDither;config.opacity=.5f;
    assert(hud.create(config));
    auto draw=[](ft::Canvas& c,ft::Rect r){c.fill(r,{1,0,0,1});};
    assert(hud.render(draw));
    auto win=(Window)(uintptr_t)hud.native_window();
    assert(solid_pixels(p.display,win,16,160)==area/2);
    assert(hud.set_transparency(ft::WindowTransparency::BayerDither,.8f,dots));
    assert(hud.render(draw));assert(solid_pixels(p.display,win,16,160)==0);
    hud.close();
    ft::shutdown();
}
#endif
int main(int argc,char** argv) {
    ftui::internal::DitherRanks ranks;
    for (int n:{4,5,7,8,16,32}) {
        ft::DitherStyle dots;dots.pattern=ft::DitherPattern::Halftone;
        std::vector<uint32_t> px(n*n,0x80643311);
        ranks.apply(px.data(),n,n,n*4,.8f,n,dots);
        assert(std::count(px.begin(),px.end(),0x80643311u)==int(.8f*n*n+.5f));
        assert(!ranks.update(n,dots.pattern));
    }
#ifndef _WIN32
    if(argc>1)check_window(std::strcmp(argv[1],"--gpu")==0);
#endif
    std::puts("Window dither checks passed.");
}

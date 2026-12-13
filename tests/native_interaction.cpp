#define FT_IMPLEMENTATION
#include "../ft.hpp"
#include <cassert>

#ifndef _WIN32
using namespace ftui::internal;

static void reset_frame(float x=0,float y=0) {
    g_input={};
    g_input.mouse_x=x;g_input.mouse_y=y;
    g_ctx.cursor_x=g_ctx.cursor_y=0;
    g_ctx.content_region={0,0,500,450};
    g_ctx.pointer=PointerShape::Arrow;
    g_ctx.tab_stops.clear();
    g_dt=1.f/60;
    g_redraw_requested=false;
}
static void controls() {
    auto* surface=cairo_image_surface_create(CAIRO_FORMAT_ARGB32,500,450);
    g_renderer.cr=cairo_create(surface);
    g_drawing=true;
    g_style=ftui::one_dark_style();
    reset_effect_state(true);

    reset_frame(60,12);
    g_dt=3; // First hover after an idle period.
    g_input.mouse_pressed=g_input.mouse_down=true;
    ftui::button("Press");
    auto& motion=motion_slot_for(hash_str("Press"));
    assert(motion.hover>0 && motion.hover<1 && motion.active==1 && needs_frame());
    assert(g_ctx.pointer==PointerShape::Hand);
    reset_frame(60,12);
    g_input.mouse_released=true;
    assert(ftui::button("Press"));
    reset_frame();
    ftui::text("No button on this page");
    assert(!needs_frame());

    reset_frame();
    ftui::begin_disabled();ftui::button("Skipped");ftui::end_disabled();
    ftui::button("Available");
    assert(g_ctx.tab_stops.size()==1 && g_ctx.tab_stops[0]==hash_str("Available"));

    auto panel=[] {
        ftui::scroll_area("Panel",140,[] {
            ftui::button("First");
            ftui::spacing(230);
            ftui::button("Last");
        });
    };
    reset_frame();panel();
    auto& area=scroll_slot_for(hash_str("Panel")^0x442211);
    reset_frame(80,60);g_input.wheel_y=-80;panel();
    assert(area.current>0 && area.current<80 && needs_frame());
    for (int i=0;i<30 && needs_frame();++i) {reset_frame(80,60);panel();}
    assert(!needs_frame() && area.current==80);
    reset_frame(80,250);g_input.mouse_pressed=true;panel();
    assert(g_ctx.active_id==0 && g_ctx.pointer==PointerShape::Arrow);
    reset_frame();g_ctx.reveal_focus=true;set_widget_focus(hash_str("Last"));panel();
    assert(area.target>80);
    g_ctx.reveal_focus=false;

    const char* rows[]={"0","1","2","3","4","5","6","7","8","9"};
    int selected=0;
    auto list=[&]{ftui::listbox("List",rows,10,&selected,3);};
    reset_frame(90,60);g_input.wheel_y=-80;list();
    for (int i=0;i<30;++i) {reset_frame(90,60);list();}
    auto& scrolled=scroll_slot_for(hash_str("List")^0x774411);
    assert(selected==0 && scrolled.current==80 && !needs_frame());
    reset_frame();set_widget_focus(hash_str("List"));g_input.key_down=true;list();
    assert(selected==1 && scrolled.target<80);

    char buf[64]="Input text";
    reset_frame(9,40);g_input.mouse_pressed=g_input.mouse_down=true;
    ftui::input("Name",buf,sizeof(buf));
    assert(g_ctx.pointer==PointerShape::Text && g_text_cursor==0);
    reset_frame(200,40);g_input.mouse_released=true;
    ftui::input("Name",buf,sizeof(buf));
    assert(g_text_sel_anchor==0 && g_text_cursor==int(strlen(buf)));
    float value=0;
    reset_frame(12,40);g_input.mouse_pressed=g_input.mouse_down=true;
    ftui::slider_float("Size",&value,0,1);
    assert(g_ctx.pointer==PointerShape::Horizontal);
    reset_frame(420,40);g_input.mouse_released=true;
    ftui::slider_float("Size",&value,0,1);
    assert(value==1 && !g_ctx.active_id);

    reset_effect_state(false);
    reset_frame();panel(); // Measure the newly created panel before wheel input.
    reset_frame(20,40);g_input.wheel_y=-80;panel();
    assert(area.current==area.target && area.current==80);
    g_drawing=false;
    cairo_destroy(g_renderer.cr);cairo_surface_destroy(surface);g_renderer.cr=nullptr;
}

// Queue two separate clicks before the app pumps. They must not collapse into one.
static void native_events() {
    ft::Config cfg;cfg.mode=ft::Mode::Gui;cfg.width=320;cfg.height=220;
    cfg.fps_limit=0;cfg.enable_effects=false;
    assert(ft::create_window(cfg));
    auto* d=g_platform.display;
    XSync(d,False);
    for (int y:{30,80}) for (int type:{ButtonPress,ButtonRelease}) {
        XEvent e={};e.xbutton.type=type;e.xbutton.display=d;
        e.xbutton.window=g_platform.window;e.xbutton.button=Button1;
        e.xbutton.x=60;e.xbutton.y=y;
        XSendEvent(d,g_platform.window,False,type==ButtonPress?ButtonPressMask:ButtonReleaseMask,&e);
    }
    XSync(d,False);
    int first=0,second=0;
    for (int i=0;i<4;i++) {
        ft::request_redraw();assert(ft::pump());ft::begin();
        first+=ft::button("First");second+=ft::button("Second");
        ft::end();
    }
    assert(first==1 && second==1);
    ft::request_focus("Name");
    char name[32]="Hello";
    for (int i=0;i<2;++i) {
        ft::request_redraw();assert(ft::pump());ft::begin();
        ft::input("Name",name,sizeof(name));ft::end();
    }
    assert(!g_redraw_requested && g_ctx.caret_deadline);
    auto start=clock_ms();
    int frames=0;
    while (clock_ms()-start<440) {
        ++frames;
        assert(ft::pump());ft::begin();ft::input("Name",name,sizeof(name));ft::end();
    }
    std::printf("Idle frames %d\n",frames);
    assert(frames<10 && clock_ms()-start<1200);
    std::printf("Two queued clicks delivered. Idle caret woke after %lld ms.\n",clock_ms()-start);
    ft::shutdown();
}
#endif
int main(int argc,char**) {
#ifndef _WIN32
    controls();
    if(argc>1) native_events();
#endif
    std::puts("Native interaction checks passed.");
}

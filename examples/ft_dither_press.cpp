#define FT_IMPLEMENTATION
#include "../ft.hpp"
int main(int argc,char** argv){
    ft::Config config;
    config.title="FT  /  Dither Press";
    config.width=770;config.height=546;
    if(!ft::create_window(config,argc,argv))return 1;
    ft::set_deep_theme("dither-press");
    float amount=.62f;
    bool reverse=false;
    int pattern=0;
    char label[80]="Dither Press";
    while(ft::pump()){
        ft::begin();
        const auto s=ft::get_style();
        ft::canvas("Press proof",142,[&](ft::Canvas& c,ft::Rect r,const ft::FrameInput&){
            auto paper=reverse?s.accent:s.background, ink=reverse?s.background:s.accent;
            c.fill(r,paper);
            const int band[8]={0,4,2,6,1,5,3,7};
            float start=r.w*.52f;
            for(int y=0;y<r.h;y+=2)for(int x=0;x<r.w-start-1;x+=2){
                int i=x/2,j=y/2;
                float u=(x+y*.3f)/(r.w-start);
                int rank=band[(i+j)&7];
                if(pattern==1)rank=band[(i-j)&7];
                if(pattern==2)rank=band[(i+2*((j+i/2)%8>4))&7];
                if(rank<8*amount*u)c.fill({r.x+start+x,r.y+y,2,2},ink);
            }
            for(int i=0;i<3;i++) for(int y=0;y<16;y++)c.fill({r.x+16+i*10-y*.43f,r.y+16+y,7,1},ink);
            c.text("FT   /   NATIVE",{r.x+56,r.y+8,r.w-60,32},ink,{14,true,ftui::Align::Start,"IBM Plex Mono"});
            c.text(label,{r.x+10,r.y+44,start-12,65},reverse?s.background:s.text,{r.w>620?38.f:26.f,true,ftui::Align::Start,"Archivo Black"});
            c.text("08 × 08    /    INK PROOF",{r.x+12,r.y+102,start-12,28},ink,{13,true,ftui::Align::Start,"IBM Plex Mono"});
        });
        ft::row(3,[&](){
            const char* labels[]={"RISING","FALLING","BROKEN"};
            for(int i=0;i<3;i++)if(i==pattern?ft::button(labels[i],ft::ColorRole::Accent):ft::button(labels[i]))pattern=i;
        });
        ft::input("TITLE",label,sizeof label);
        ft::slider_float("INK DENSITY",&amount,0.f,1.f);
        ft::ProgressStyle bar; bar.height=24; bar.label="COVERAGE"; ft::progress_bar(amount,bar);
        ft::checkbox("Reverse paper and ink",&reverse);
        ft::row(2,[&](){
            if(ft::button("RESET")){strcpy(label,"Dither Press");reverse=false;amount=.62f;pattern=0;}
            if(ft::button("PROOF",ft::ColorRole::Accent))ft::toast_success("Proof ready");
        });
        ft::end();
    }
    ft::shutdown();
}

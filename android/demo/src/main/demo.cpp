#define FT_IMPLEMENTATION
#include "ft.hpp"
#include <cstdlib>

static void bill_splitter() {
    static char bill[20]="84.00";
    static float tip=15;
    static bool split=true,round_up=false;

    ft::begin();
    ft::heading("Split the bill");
    ft::input("Bill amount",bill,sizeof(bill),ft::InputFlags::CharsDecimal);
    ft::slider_float("Tip (%)",&tip,0,30);
    ft::checkbox("Split between two",&split);
    ft::checkbox("Round up to whole dollars",&round_up);
    ft::separator();

    std::string number=bill;
    for (char& ch:number) if (ch==',') ch='.';
    char* end=nullptr;
    double amount=std::strtod(number.c_str(),&end);
    if (!number.empty() && !*end && amount>=0 && amount<=9999999) {
        double total=amount*(1+tip/100.);
        if (split) total/=2;
        if (round_up) total=std::ceil(total);
        char result[64];
        std::snprintf(result,sizeof(result),"$%.2f %s",total,split?"each":"total");
        ft::heading(result);
    } else ft::text("Enter an amount between 0 and 9999999.");
    if (ft::button("Reset")) {
        std::strcpy(bill,"84.00");
        tip=15;split=true;round_up=false;
        ft::toast_success("Values reset");
    }
    ft::end();
}

#ifdef __ANDROID__
FT_ANDROID_APP(bill_splitter)
#else
int main(int argc,char** argv) {
    ft::Config config;
    config.title="FT Controls";
    if (!ft::create_window(config,argc,argv)) return 1;
    while (ft::pump()) bill_splitter();
    ft::shutdown();
}
#endif

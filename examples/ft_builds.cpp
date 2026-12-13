// A sample build monitor using the same data and controls on all three backends.
#define FT_IMPLEMENTATION
#include "../ft.hpp"

int main(int argc,char** argv) {
    ft::Config config;
    config.title="Build activity";
    config.width=940;
    config.height=710;
    config.web_host="127.0.0.1";
    config.web_port=18765;
    config.web_respect_browser_dark_mode=true;
    if (!ft::create_window(config,argc,argv)) return 1;

    const std::vector<std::string> headers={"Project","Platform","Branch","Result","Seconds"};
    const ft::TableRows builds={
        {"Desktop","Linux","main","Passed","42"},
        {"Editor","Windows","release","Passed","106"},
        {"Mobile","Android","main","Failed","9"},
        {"Website","Linux","preview","Passed","28"},
        {"Desktop","Windows","main","Passed","91"},
        {"Editor","Linux","release","Passed","48"},
        {"Docs","Linux","main","Passed","12"},
        {"Mobile","Android","release","Passed","147"},
        {"Desktop","macOS","release","Passed","84"},
        {"Docs","Linux","preview","Failed","5"},
        {"Website","Linux","main","Passed","23"},
        {"Editor","macOS","main","Passed","64"}
    };
    const std::vector<float> volume={11,12,10,14,16,15,12,14,18,16,18,21,17,19,21,25,24,26,23,29,30};
    const std::vector<float> success={88,92,95,94,91,92,96,98,97,96,99,95,94,98,99,97,98,100,98,99,98};
    const std::vector<float> duration={78,72,76,83,80,74,72,68,70,64,62,68,64,57,59,61,55,59,56,52,48};
    char query[96]={};
    ft::TableState table;
    ft::TableOptions opts;
    opts.visible_rows=ft::active_mode()==ft::Mode::Tui?4:8;
    opts.numeric_columns={4};
    opts.marker=[&](int source,int column) {
        if (column!=3) return ft::DataColor::Plain;
        return builds[source][column]=="Passed"?ft::DataColor::Success:ft::DataColor::Warning;
    };
    while (ft::pump()) {
        ft::begin();
        if (ft::active_mode()==ft::Mode::Gui) ft::heading(config.title);
        ft::row(3,[&]{
            ft::metric("Builds today","30",volume);
            ft::metric("Pass rate · 7 days","98%",success,ft::DataColor::Success);
            ft::metric("Median time · 7 days","48 s",duration,ft::DataColor::Warning);
        });
        ft::input("Search builds",query,sizeof(query));
        opts.filter=query;
        ft::table("Recent builds",headers,builds,table,opts);
        if (table.selected_row>=0) {
            const auto& run=builds[table.selected_row];
            std::string summary=run[0]+" on "+run[1]+"  /  "+run[2]+"  /  "+run[3]+" in "+run[4]+" s";
            ft::text(summary.c_str());
        }
        ft::end();
    }
    ft::shutdown();
}

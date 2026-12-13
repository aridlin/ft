#define FT_IMPLEMENTATION
#include "../ft.hpp"
#include <cassert>
#include <limits>

static void sorting() {
    ft::TableRows rows={{"alpha","10"},{"ALPHA","2"},{"gamma","2.0"},{"delta","NaN"},{"other"},{"item","2x"}};
    ft::TableState state;
    ft::TableOptions opts;
    state.sort_column=1;
    state.selected_row=2;
    auto order=[&]{return ftui::table_order(rows,2,state,opts);};
    assert((order()==std::vector<int>{4,0,1,2,5,3}));
    opts.numeric_columns={1};
    assert((order()==std::vector<int>{1,2,0,3,4,5}));
    state.descending=true;
    assert((order()==std::vector<int>{0,1,2,3,4,5}));
    rows[0][1].assign("-1"); // Same container, cell and length, different order.
    assert((order()==std::vector<int>{1,2,0,3,4,5}));
    state.first_row=4;
    opts.filter="alPh";
    assert((order()==std::vector<int>{1,0}));
    assert(state.first_row==0 && state.selected_row==2 && state.matching_rows==2);
    rows[2][0]="Alpha";
    assert((order()==std::vector<int>{1,2,0}));
    rows.clear();
    assert(order().empty() && state.selected_row==-1);
    state.sort_column=-1;
    rows={{"a"},{"B"},{"b"}};
    opts.filter="b";
    assert((order()==std::vector<int>{1,2}));
}

static void web() {
    ft::detail::active_mode_ref()=ft::Mode::Web;
    auto& w=ftht::internal::ctx();
    ft::TableRows rows={{"a##b","20"},{"<unsafe>","3"},{"last","100"}};
    ft::TableState state;
    ft::TableOptions opts;
    opts.visible_rows=2;
    opts.numeric_columns={1};
    opts.marker=[](int row,int col){return row==1 && col==1?ft::DataColor::Warning:ft::DataColor::Plain;};
    auto render=[&](const char* action) {
        w.out.clear();
        w.params={{"_ftht_action",ftht::internal::widget_id("Items##test")+action}};
        return ft::table("Items##test",{"Name","Time"},rows,state,opts);
    };
    assert(render("_h1"));
    assert(w.out.find("aria-sort=\"ascending\"")!=std::string::npos);
    assert(w.out.find("&lt;unsafe&gt;")<w.out.find("a##b"));
    assert(w.out.find("var(--warning)")!=std::string::npos);
    assert(w.out.find("##test")==std::string::npos);
    assert(render("_r1") && state.selected_row==1 && w.out.find("aria-current")!=std::string::npos);
    assert(!render("_next") && state.first_row==2);
    assert(w.out.find("last")!=std::string::npos && w.out.find("a##b")==std::string::npos);
    assert(!render("_r0") && state.selected_row==1); // Not visible.
    ftht::begin_disabled();
    assert(!render("_prev") && state.first_row==2);
    ftht::end_disabled();
    opts.filter="absent";
    assert(!render("") && state.matching_rows==0 && w.out.find("No matches")!=std::string::npos);
    w.out.clear();
    ft::heading("<script>");
    ft::metric("A & B","<b>",{NAN,1,2,INFINITY});
    assert(w.out.find("&lt;script&gt;")!=std::string::npos && w.out.find("A &amp; B")!=std::string::npos);
    assert(w.out.find("&lt;b&gt;")!=std::string::npos && w.out.find("<polyline")!=std::string::npos);
    assert(ft::detail::trend({NAN,-INFINITY},10).empty());
    assert(ft::detail::trend({1},10).front()==.5f);
    std::vector<float> samples(50000,2);
    samples[512]=1000;
    auto points=ft::detail::trend(samples,100);
    assert(points.size()<=200 && *std::max_element(points.begin(),points.end())==1);
    float m=std::numeric_limits<float>::max();
    assert((ft::detail::trend({-m,m},100)==std::vector<float>{0,1}));
}

static void terminal() {
    ft::detail::active_mode_ref()=ft::Mode::Tui;
    auto& app=ftti::detail::app();
    app.cells.resize(app.width*app.height);
    ft::TableState state;
    ft::TableOptions opts;
    opts.visible_rows=2;
    auto render=[&] {
        app.cursor_y=2;
        bool changed=ft::table("Tasks",{"Name","Group"},{{"b","X"},{"a","Y"},{"c","X"}},state,opts);
        app.in={};
        return changed;
    };
    app.in.right=true;
    assert(render() && state.sort_column==0);
    app.in.down=true;
    assert(render() && state.selected_row==1);
    app.in.enter=true;
    assert(render() && state.descending);
    app.in.up=true;
    assert(render() && state.selected_row==0);
    app.in.down=true;
    assert(render() && state.first_row==1);
    opts.filter="x";
    assert(!render() && state.matching_rows==2 && state.first_row==0);
    app.disabled_depth=1;
    app.in.right=true;
    assert(!render() && state.sort_column==0);
}

int main() {
    sorting();
    web();
    terminal();
    std::puts("App widgets passed.");
}

package dev.ft;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.Objects;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Android owns the main loop. C++ supplies the widgets and handles their events. */
public abstract class FtActivity extends Activity {
    private static final int HEADING=0, TEXT=1, CHECK=2, SLIDER=3, BUTTON=4,
            FIELD=5, DIVIDER=6, PROGRESS=7, TOAST=8;
    private static final int BG=0xff12161f, PANEL=0xff1c2330, INK=0xfff1f5fc,
            MUTED=0xffacb9ce, ACCENT=0xff80baff;
    private LinearLayout column;
    private boolean binding;
    private int index;
    private native void drawNative(byte[] action,float amount,byte[] value);

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable surface(int color) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(12));
        return bg;
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        column=new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setFocusableInTouchMode(true);
        column.setPadding(dp(20),dp(10),dp(20),dp(24));
        FrameLayout center=new FrameLayout(this);
        center.addView(column,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER_HORIZONTAL));
        center.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int width=Math.min(r-l,dp(600));
            ViewGroup.LayoutParams p=column.getLayoutParams();
            if (width>0 && width!=p.width) {p.width=width;column.setLayoutParams(p);}
        });
        scroll.addView(center,new ScrollView.LayoutParams(-1,-2));
        setContentView(scroll);
        render(null,0,null);
    }

    private void render(String key,float amount,String value) {
        if (binding || isFinishing() || isDestroyed()) return;
        binding=true;
        index=0;
        try {
            drawNative(key==null?null:key.getBytes(UTF_8),amount,value==null?null:value.getBytes(UTF_8));
            if (index<column.getChildCount()) column.removeViews(index,column.getChildCount()-index);
        } finally { binding=false; }
    }

    private TextView label(int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setTextSize(size);t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    // Reuse views so a drag or IME composing span survives the next C++ frame.
    private final class Row extends LinearLayout {
        final int kind;
        final String key;
        TextView caption;
        EditText edit;
        Switch toggle;
        ProgressBar bar;
        Row(int type,String id) {
            super(FtActivity.this);
            kind=type;key=id;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(48));
            int pad=dp(16);
            switch (kind) {
                case HEADING:
                    caption=label(28,INK,true);
                    if (android.os.Build.VERSION.SDK_INT>=28) caption.setAccessibilityHeading(true);
                    addView(caption);break;
                case TEXT:
                    caption=label(16,MUTED,false);addView(caption);break;
                case DIVIDER:
                    setMinimumHeight(dp(1));setBackgroundColor(0xff3c495e);break;
                case CHECK:
                    toggle=new Switch(getContext());
                    toggle.setTextColor(INK);toggle.setTextSize(16);
                    toggle.setPadding(pad,0,pad,0);
                    toggle.setMinimumHeight(dp(56));
                    toggle.setBackground(surface(PANEL));
                    toggle.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{ACCENT,MUTED}));
                    toggle.setOnCheckedChangeListener((v,on)->render(key,on?1:0,null));
                    addView(toggle,-1,-2);break;
                case FIELD:
                    caption=label(14,MUTED,true);addView(caption);
                    edit=new EditText(getContext());
                    edit.setSingleLine(true);edit.setTextSize(20);
                    edit.setTextColor(INK);edit.setMinHeight(dp(52));
                    edit.setPadding(pad,0,pad,0);
                    edit.setBackground(surface(PANEL));
                    edit.setId(View.generateViewId());
                    caption.setLabelFor(edit.getId());
                    edit.addTextChangedListener(new TextWatcher() {
                        public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
                        public void onTextChanged(CharSequence s,int start,int before,int count) {}
                        public void afterTextChanged(Editable s) {
                            if (!binding) render(key,0,s.toString());
                        }
                    });
                    LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,-2);
                    ep.topMargin=dp(6);
                    addView(edit,ep);break;
                case BUTTON:
                    Button action=new Button(getContext());
                    caption=action;action.setAllCaps(false);action.setTextSize(16);
                    action.setMinHeight(dp(54));
                    action.setTextColor(BG);action.setTypeface(Typeface.DEFAULT_BOLD);
                    action.setBackground(new android.graphics.drawable.RippleDrawable(
                            ColorStateList.valueOf(0x33000000),surface(ACCENT),null));
                    action.setOnClickListener(v->{
                        render(key,0,null);
                        // A button can change state used by an earlier field.
                        render(null,0,null);
                    });
                    addView(action,-1,-2);break;
                case SLIDER:
                case PROGRESS:
                    setBackground(surface(PANEL));setPadding(pad,dp(12),pad,dp(6));
                    caption=label(15,INK,true);addView(caption);
                    if (kind==SLIDER) {
                        SeekBar seek=new SeekBar(getContext());
                        seek.setMinimumHeight(dp(48));
                        seek.setThumbTintList(ColorStateList.valueOf(ACCENT));
                        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                            public void onStartTrackingTouch(SeekBar s) {}
                            public void onStopTrackingTouch(SeekBar s) {}
                            public void onProgressChanged(SeekBar s,int n,boolean user) {
                                if (user) render(key,n/1000f,null);
                            }
                        });
                        bar=seek;
                    } else bar=new ProgressBar(getContext(),null,android.R.attr.progressBarStyleHorizontal);
                    bar.setMax(1000);bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
                    addView(bar,-1,-2);break;
            }
        }
        void bind(String name,float position,String data,boolean enabled) {
            setAlpha(enabled?1:.5f);
            for (int i=0;i<getChildCount();i++) getChildAt(i).setEnabled(enabled);
            if (caption!=null) {
                String title=kind==SLIDER?name+"    "+data:name;
                if (!title.contentEquals(caption.getText())) caption.setText(title);
            }
            if (toggle!=null) {
                toggle.setText(name);
                toggle.setChecked(position!=0);
            }
            if (bar!=null) {
                bar.setContentDescription(name);
                bar.setProgress(Math.round(position*1000));
            }
            if (edit!=null) {
                int type=position==1?InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL:InputType.TYPE_CLASS_TEXT;
                if (edit.getInputType()!=type) edit.setInputType(type);
                if (!data.contentEquals(edit.getText())) {
                    edit.setText(data);
                    edit.setSelection(data.length());
                }
            }
        }
    }

    // Called synchronously by ft_android.hpp. Strings are standard UTF-8.
    private void emit(int kind,byte[] label,float position,byte[] data,boolean enabled) {
        String name=new String(label,UTF_8);
        if (kind==TOAST) { Toast.makeText(this,name,Toast.LENGTH_SHORT).show();return; }
        String id=(kind==HEADING || kind==TEXT || kind==DIVIDER || kind==PROGRESS)?null:name;
        int suffix=name.indexOf("##");
        if (suffix>=0) name=name.substring(0,suffix);
        Row row=(Row)column.getChildAt(index);
        if (row==null || row.kind!=kind || !Objects.equals(id,row.key)) {
            if (row!=null) column.removeViewAt(index);
            row=new Row(kind,id);
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
            params.topMargin=dp(12);
            column.addView(row,index,params);
        }
        index++;
        row.bind(name,position,new String(data,UTF_8),enabled);
    }
}

package dev.ft;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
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
            MUTED=0xffacb9ce, ACCENT=0xff80baff, BORDER=0xff3c495e,
            INPUT=0xff151b26, BUTTON_FACE=0xff283346;
    private LinearLayout column;
    private boolean binding;
    private int index;
    private native void drawNative(byte[] action,float amount,byte[] value);

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable surface(int fill,int edge) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1),edge);
        return bg;
    }
    private Drawable control(boolean field) {
        StateListDrawable faces=new StateListDrawable();
        faces.addState(new int[]{android.R.attr.state_pressed},
                surface(field?INPUT:0xff3b5273,ACCENT));
        faces.addState(new int[]{android.R.attr.state_focused},
                surface(field?INPUT:0xff33455f,ACCENT));
        faces.addState(new int[]{android.R.attr.state_hovered},
                surface(field?PANEL:0xff33455f,0xff60738e));
        faces.addState(new int[]{},surface(field?INPUT:BUTTON_FACE,BORDER));
        return field?faces:new RippleDrawable(ColorStateList.valueOf(0x2880baff),faces,null);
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
        column.setPadding(dp(16),dp(8),dp(16),dp(24));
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
        CheckBox toggle;
        TextView readout;
        ProgressBar bar;
        Row(int type,String id) {
            super(FtActivity.this);
            kind=type;key=id;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinimumHeight(dp(48));
            int pad=dp(12);
            switch (kind) {
                case HEADING:
                    caption=label(23,INK,true);
                    if (android.os.Build.VERSION.SDK_INT>=28) caption.setAccessibilityHeading(true);
                    addView(caption);break;
                case TEXT:
                    setMinimumHeight(dp(24));caption=label(15,INK,false);addView(caption);break;
                case DIVIDER:
                    setMinimumHeight(dp(1));setBackgroundColor(BORDER);break;
                case CHECK:
                    toggle=new CheckBox(getContext());
                    toggle.setButtonTintList(null);
                    toggle.setButtonDrawable(R.drawable.ft_check);
                    toggle.setTextColor(INK);toggle.setTextSize(15);
                    toggle.setPaddingRelative(dp(10),0,0,0);
                    toggle.setMinimumHeight(dp(48));
                    toggle.setOnCheckedChangeListener((v,on)->render(key,on?1:0,null));
                    addView(toggle,-1,-2);break;
                case FIELD:
                    caption=label(14,MUTED,true);addView(caption);
                    edit=new EditText(getContext());
                    edit.setSingleLine(true);edit.setTextSize(17);
                    edit.setTextColor(INK);edit.setMinHeight(dp(48));
                    edit.setPadding(pad,0,pad,0);
                    edit.setBackground(control(true));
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
                    caption=action;action.setAllCaps(false);action.setTextSize(15);
                    action.setMinHeight(dp(48));action.setStateListAnimator(null);
                    action.setTextColor(INK);action.setTypeface(Typeface.DEFAULT_BOLD);
                    action.setBackground(control(false));
                    action.setOnClickListener(v->{
                        render(key,0,null);
                        // A button can change state used by an earlier field.
                        render(null,0,null);
                    });
                    addView(action,-1,-2);break;
                case SLIDER:
                case PROGRESS:
                    LinearLayout header=new LinearLayout(getContext());
                    header.setGravity(Gravity.CENTER_VERTICAL);
                    caption=label(14,MUTED,true);
                    header.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
                    addView(header,-1,-2);
                    if (kind==SLIDER) {
                        readout=label(14,INK,true);
                        readout.setBackground(surface(INPUT,BORDER));
                        readout.setPadding(dp(9),dp(3),dp(9),dp(3));
                        header.addView(readout);
                        SeekBar seek=new SeekBar(getContext());
                        seek.setMinimumHeight(dp(48));
                        seek.setThumbTintList(null);
                        GradientDrawable thumb=surface(INK,ACCENT);
                        thumb.setShape(GradientDrawable.OVAL);
                        thumb.setSize(dp(18),dp(18));thumb.setStroke(dp(3),ACCENT);
                        seek.setThumb(thumb);seek.setThumbOffset(dp(9));
                        seek.setPadding(dp(10),0,dp(10),0);
                        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                            public void onStartTrackingTouch(SeekBar s) {}
                            public void onStopTrackingTouch(SeekBar s) {}
                            public void onProgressChanged(SeekBar s,int n,boolean user) {
                                if (user) render(key,n/1000f,null);
                            }
                        });
                        bar=seek;
                    } else bar=new ProgressBar(getContext(),null,android.R.attr.progressBarStyleHorizontal);
                    bar.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER));
                    bar.setMax(1000);bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
                    addView(bar,-1,-2);break;
            }
        }
        void bind(String name,float position,String data,boolean enabled) {
            setAlpha(enabled?1:.5f);
            for (int i=0;i<getChildCount();i++) getChildAt(i).setEnabled(enabled);
            if (caption!=null && !name.contentEquals(caption.getText())) caption.setText(name);
            if (readout!=null && !data.contentEquals(readout.getText())) readout.setText(data);
            if (toggle!=null) {
                if (!name.contentEquals(toggle.getText())) toggle.setText(name);
                toggle.setChecked(position!=0);
            }
            if (bar!=null) {
                bar.setContentDescription(kind==SLIDER?name+" "+data:name);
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
            params.topMargin=dp(kind==CHECK?0:kind==SLIDER?16:8);
            column.addView(row,index,params);
        }
        index++;
        row.bind(name,position,new String(data,UTF_8),enabled);
    }
}

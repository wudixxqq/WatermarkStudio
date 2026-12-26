package com.zaka.watermark;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 1001;
    private static final int REQ_LOC_PERM = 1002;
    private static final int REQ_STORE_PERM = 1003;

    private static final int[] SWATCH_COLORS = {
            0xFFFFFFFF, 0xFF000000, 0xFFFFD400, 0xFFFF6B4A, 0xFF4FC3F7,
            0xFF6BE58A, 0xFFFF7AD9, 0xFFB388FF, 0xFFD0D0D0, 0xFF00E5A0
    };
    private static final String[] PATTERNS = {
            "yyyy-MM-dd HH:mm", "yyyy年MM月dd日 HH:mm", "MM/dd HH:mm", "yyyy-MM-dd", "HH:mm"
    };

    private WatermarkConfig cfg = new WatermarkConfig();
    private boolean useExif = false;
    private boolean restoring = false;
    private final List<Uri> uris = new ArrayList<>();
    private final List<String> names = new ArrayList<>();

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Random random = new Random();

    private PreviewView preview;
    private LinearLayout thumbRow, styleRows, colorRow, fontRow, chipRow, rowFixed, rowRandom, progressBox;
    private TextView tvCount, tvSizeVal, tvAlphaVal, tvProgress, tvJitterVal;
    private EditText etPattern, etAddress, etCustom, etStep, etRandMin, etRandMax;
    private SeekBar sbSize, sbAlpha, sbJitter;
    private CheckBox cbStroke, cbUseExif, cbJitter;
    private Switch swExif;
    private RadioGroup rgMode;
    private ProgressBar progress;
    private Button btnTime;
    private final List<View> swatches = new ArrayList<>();
    private final List<View> styleChips = new ArrayList<>();
    private final List<Integer> styleValues = new ArrayList<>();
    private final List<TextView> fontChips = new ArrayList<>();

    private int selectedColor = 0;
    private boolean busy = false;
    private boolean pendingAfterStoragePerm = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        TargetStyles.init(getApplicationContext());
        Fonts.init(getApplicationContext());
        bind();
        loadConfig();
        setupStyles();
        setupColors();
        setupFonts();
        setupChips();
        restoring = true;
        try {
            wire();
            applyConfigToUi();
        } finally {
            restoring = false;
        }
        preview.setConfig(cfg);
        preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
        preview.invalidate();
    }

    private void loadConfig() {
        useExif = ConfigStore.load(this, cfg);
        selectedColor = colorIndex(cfg.textColor);
    }

    private void saveConfig() {
        if (restoring) {
            return;
        }
        ConfigStore.save(this, cfg, useExif);
    }

    private int colorIndex(int color) {
        for (int i = 0; i < SWATCH_COLORS.length; i++) {
            if (SWATCH_COLORS[i] == color) {
                return i;
            }
        }
        return -1;
    }

    /** 把当前配置回填到所有界面控件（不触发监听器回写/保存） */
    private void applyConfigToUi() {
        etPattern.setText(cfg.timePattern);
        etAddress.setText(cfg.address);
        etCustom.setText(cfg.customText);
        etStep.setText(String.valueOf(cfg.stepMinutes));
        etRandMin.setText(String.valueOf(cfg.randMin));
        etRandMax.setText(String.valueOf(cfg.randMax));

        sbSize.setProgress(clampInt(Math.round(cfg.sizeRatio * 1000f) - 15, 0, sbSize.getMax()));
        sbAlpha.setProgress(clampInt(cfg.alpha - 20, 0, sbAlpha.getMax()));
        sbJitter.setProgress(clampInt(cfg.gpsJitterMeters, 0, sbJitter.getMax()));
        tvSizeVal.setText(String.format(Locale.US, "%.1f%%", cfg.sizeRatio * 100f));
        tvAlphaVal.setText(Math.round(cfg.alpha * 100f / 255f) + "%");
        tvJitterVal.setText("±" + cfg.gpsJitterMeters + " 米");

        cbStroke.setChecked(cfg.stroke);
        cbJitter.setChecked(cfg.gpsJitter);
        swExif.setChecked(cfg.writeExif);
        cbUseExif.setChecked(useExif);
        rgMode.check(cfg.advanceMode == 1 ? R.id.rb_random : R.id.rb_fixed);
        boolean fixed = cfg.advanceMode != 1;
        rowFixed.setVisibility(fixed ? View.VISIBLE : View.GONE);
        rowRandom.setVisibility(fixed ? View.GONE : View.VISIBLE);

        selectedColor = colorIndex(cfg.textColor);
        paintStyleChips();
        paintSwatches();
        paintFontChips();
        updateTimeButton();
        preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
        preview.invalidate();
    }

    private int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void resetConfig() {
        ConfigStore.reset(this);
        cfg = new WatermarkConfig();
        useExif = false;
        preview.setConfig(cfg);
        restoring = true;
        try {
            applyConfigToUi();
        } finally {
            restoring = false;
        }
        preview.setConfig(cfg);
        preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
        preview.invalidate();
        saveConfig();
    }

    private void confirmReset() {
        new AlertDialog.Builder(this)
                .setTitle("恢复默认配置")
                .setMessage("将把水印位置、样式、字体、外观、内容、批量递增和 EXIF 等配置恢复为默认值，已选图片不受影响。")
                .setNegativeButton("取消", null)
                .setPositiveButton("恢复默认", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        resetConfig();
                        toast("已恢复默认配置");
                    }
                })
                .show();
    }

    private void bind() {
        preview = findViewById(R.id.preview);
        thumbRow = findViewById(R.id.thumb_row);
        styleRows = findViewById(R.id.style_rows);
        colorRow = findViewById(R.id.color_row);
        fontRow = findViewById(R.id.font_row);
        chipRow = findViewById(R.id.chip_row);
        rowFixed = findViewById(R.id.row_fixed);
        rowRandom = findViewById(R.id.row_random);
        progressBox = findViewById(R.id.progress_box);
        tvCount = findViewById(R.id.tv_count);
        tvSizeVal = findViewById(R.id.tv_size_val);
        tvAlphaVal = findViewById(R.id.tv_alpha_val);
        tvProgress = findViewById(R.id.tv_progress);
        etPattern = findViewById(R.id.et_pattern);
        etAddress = findViewById(R.id.et_address);
        etCustom = findViewById(R.id.et_custom);
        etStep = findViewById(R.id.et_step);
        etRandMin = findViewById(R.id.et_rand_min);
        etRandMax = findViewById(R.id.et_rand_max);
        sbSize = findViewById(R.id.sb_size);
        sbAlpha = findViewById(R.id.sb_alpha);
        sbJitter = findViewById(R.id.sb_jitter);
        tvJitterVal = findViewById(R.id.tv_jitter_val);
        cbStroke = findViewById(R.id.cb_stroke);
        cbUseExif = findViewById(R.id.cb_use_exif);
        cbJitter = findViewById(R.id.cb_jitter);
        swExif = findViewById(R.id.sw_exif);
        rgMode = findViewById(R.id.rg_mode);
        progress = findViewById(R.id.progress);
        btnTime = findViewById(R.id.btn_time);

        InputFilter[] f = new InputFilter[]{new InputFilter.LengthFilter(3)};
        etStep.setFilters(f);
        etRandMin.setFilters(f);
        etRandMax.setFilters(f);
    }

    private void setupColors() {
        int size = dp(34);
        for (int i = 0; i < SWATCH_COLORS.length; i++) {
            final int idx = i;
            View v = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.rightMargin = dp(9);
            v.setLayoutParams(lp);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    selectedColor = idx;
                    cfg.textColor = SWATCH_COLORS[idx];
                    paintSwatches();
                    preview.invalidate();
                    saveConfig();
                }
            });
            colorRow.addView(v);
            swatches.add(v);
        }
        paintSwatches();
    }

    private void setupStyles() {
        // 固定 3 行：选项按行优先顺序均匀分配到 3 行；超出视口宽度时由外层
        // HorizontalScrollView 整体左右滑动，3 行同步移动。
        LinearLayout[] rows = new LinearLayout[3];
        for (int r = 0; r < rows.length; r++) {
            rows[r] = new LinearLayout(this);
            rows[r].setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) {
                rlp.topMargin = dp(7);
            }
            rows[r].setLayoutParams(rlp);
            styleRows.addView(rows[r]);
        }
        int total = WatermarkStyles.COUNT + TargetStyles.count();
        int perRow = (total + rows.length - 1) / rows.length;
        for (int i = 0; i < WatermarkStyles.COUNT; i++) {
            addStyleChip(rows[Math.min(rows.length - 1, i / perRow)], WatermarkStyles.name(i), i);
        }
        for (int i = 0; i < TargetStyles.count(); i++) {
            int index = WatermarkStyles.COUNT + i;
            int style = TargetStyles.idAt(i);
            addStyleChip(rows[Math.min(rows.length - 1, index / perRow)], TargetStyles.name(style), style);
        }
        paintStyleChips();
    }

    private void addStyleChip(LinearLayout row, String name, final int style) {
        TextView chip = new TextView(this);
        chip.setText(name);
        chip.setTextSize(12.5f);
        chip.setPadding(dp(13), dp(8), dp(13), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(7);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyStyle(style);
            }
        });
        row.addView(chip);
        styleChips.add(chip);
        styleValues.add(style);
    }

    private void applyStyle(int style) {
        cfg.style = style;
        int def = TargetStyles.isTarget(style)
                ? TargetStyles.defaultAccent(style)
                : WatermarkStyles.defaultTextColor(style);
        cfg.textColor = def;
        selectedColor = -1;
        for (int i = 0; i < SWATCH_COLORS.length; i++) {
            if (SWATCH_COLORS[i] == def) {
                selectedColor = i;
                break;
            }
        }
        paintStyleChips();
        paintSwatches();
        preview.invalidate();
        saveConfig();
    }

    private void paintStyleChips() {
        for (int i = 0; i < styleChips.size(); i++) {
            TextView chip = (TextView) styleChips.get(i);
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(16));
            if (i < styleValues.size() && styleValues.get(i) == cfg.style) {
                d.setColor(0xFF20304D);
                d.setStroke(dp(1), 0xFF4F8CFF);
                chip.setTextColor(0xFFDCE8FF);
                chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            } else {
                d.setColor(0xFF1B2130);
                d.setStroke(dp(1), 0xFF2C3444);
                chip.setTextColor(0xFF9FB0CC);
                chip.setTypeface(android.graphics.Typeface.DEFAULT);
            }
            chip.setBackground(d);
        }
    }

    private void paintSwatches() {
        int size = dp(34);
        for (int i = 0; i < swatches.size(); i++) {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(SWATCH_COLORS[i]);
            if (i == selectedColor) {
                d.setStroke(dp(3), 0xFF4F8CFF);
            } else {
                d.setStroke(dp(1), 0x33FFFFFF);
            }
            View v = swatches.get(i);
            v.setBackground(d);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.width = size;
            lp.height = size;
            v.setLayoutParams(lp);
        }
    }

    private void setupFonts() {
        for (int i = 0; i < Fonts.count(); i++) {
            final int font = i;
            TextView chip = new TextView(this);
            chip.setText(Fonts.name(i));
            chip.setTextSize(13f);
            chip.setTypeface(Fonts.typeface(i, false));
            // 统一固定高度并关闭字体额外留白，避免思源黑体/宋体的字体度量差异把选项卡撑高
            chip.setIncludeFontPadding(false);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setPadding(dp(13), 0, dp(13), 0);
            int chipH = dp(34);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, chipH);
            lp.rightMargin = dp(7);
            chip.setLayoutParams(lp);
            chip.setMinHeight(chipH);
            chip.setMaxHeight(chipH);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    applyFont(font);
                }
            });
            fontRow.addView(chip);
            fontChips.add(chip);
        }
        paintFontChips();
    }

    private void applyFont(int font) {
        cfg.font = font;
        paintFontChips();
        preview.invalidate();
        saveConfig();
    }

    private void paintFontChips() {
        for (int i = 0; i < fontChips.size(); i++) {
            TextView chip = fontChips.get(i);
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(16));
            if (i == cfg.font) {
                d.setColor(0xFF20304D);
                d.setStroke(dp(1), 0xFF4F8CFF);
                chip.setTextColor(0xFFDCE8FF);
            } else {
                d.setColor(0xFF1B2130);
                d.setStroke(dp(1), 0xFF2C3444);
                chip.setTextColor(0xFF9FB0CC);
            }
            chip.setBackground(d);
        }
    }

    private void setupChips() {
        for (int i = 0; i < PATTERNS.length; i++) {
            final String pattern = PATTERNS[i];
            TextView chip = new TextView(this);
            chip.setText(pattern);
            chip.setTextSize(11.5f);
            chip.setTextColor(0xFF9FB0CC);
            chip.setPadding(dp(11), dp(7), dp(11), dp(7));
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(16));
            d.setColor(0xFF1B2130);
            d.setStroke(dp(1), 0xFF2C3444);
            chip.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(7);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    etPattern.setText(pattern);
                    etPattern.setSelection(etPattern.getText().length());
                }
            });
            chipRow.addView(chip);
        }
    }

    private void wire() {
        findViewById(R.id.btn_pick).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickImages();
            }
        });
        findViewById(R.id.btn_clear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                uris.clear();
                names.clear();
                thumbRow.removeAllViews();
                preview.setBitmap(null);
                tvCount.setText("未选择");
            }
        });

        View.OnClickListener pos = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int id = v.getId();
                if (id == R.id.btn_pos_tl) {
                    setPos(0.25f, 0.12f);
                } else if (id == R.id.btn_pos_bl) {
                    setPos(0.25f, 0.87f);
                } else if (id == R.id.btn_pos_c) {
                    setPos(0.5f, 0.5f);
                } else if (id == R.id.btn_pos_tr) {
                    setPos(0.75f, 0.12f);
                } else if (id == R.id.btn_pos_br) {
                    setPos(0.75f, 0.87f);
                }
            }
        };
        findViewById(R.id.btn_pos_tl).setOnClickListener(pos);
        findViewById(R.id.btn_pos_bl).setOnClickListener(pos);
        findViewById(R.id.btn_pos_c).setOnClickListener(pos);
        findViewById(R.id.btn_pos_tr).setOnClickListener(pos);
        findViewById(R.id.btn_pos_br).setOnClickListener(pos);

        sbSize.setMax(75);
        sbSize.setProgress(Math.round((cfg.sizeRatio * 1000f) - 15f));
        sbSize.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (restoring) {
                    return;
                }
                cfg.sizeRatio = (value + 15) / 1000f;
                tvSizeVal.setText(String.format(Locale.US, "%.1f%%", cfg.sizeRatio * 100f));
                preview.invalidate();
                saveConfig();
            }
        });

        sbAlpha.setMax(235);
        sbAlpha.setProgress(cfg.alpha - 20);
        sbAlpha.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (restoring) {
                    return;
                }
                cfg.alpha = value + 20;
                tvAlphaVal.setText(Math.round(cfg.alpha * 100f / 255f) + "%");
                preview.invalidate();
                saveConfig();
            }
        });

        sbJitter.setMax(500);
        sbJitter.setProgress(cfg.gpsJitterMeters);
        tvJitterVal.setText("±" + cfg.gpsJitterMeters + " 米");
        sbJitter.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (restoring) {
                    return;
                }
                cfg.gpsJitterMeters = value;
                tvJitterVal.setText("±" + value + " 米");
                saveConfig();
            }
        });
        cbJitter.setChecked(cfg.gpsJitter);
        cbJitter.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                if (restoring) {
                    return;
                }
                cfg.gpsJitter = isChecked;
                saveConfig();
            }
        });

        etCustom.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (restoring) {
                    return;
                }
                cfg.customText = etCustom.getText().toString();
                preview.invalidate();
                saveConfig();
            }
        });

        cbStroke.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                if (restoring) {
                    return;
                }
                cfg.stroke = isChecked;
                cfg.shadow = isChecked;
                preview.invalidate();
                saveConfig();
            }
        });
        swExif.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                if (restoring) {
                    return;
                }
                cfg.writeExif = isChecked;
                saveConfig();
            }
        });
        cbUseExif.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                if (restoring) {
                    return;
                }
                useExif = isChecked;
                saveConfig();
            }
        });

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (restoring) {
                    return;
                }
                cfg.timePattern = etPattern.getText().toString();
                cfg.address = etAddress.getText().toString();
                preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
                saveConfig();
            }
        };
        etPattern.addTextChangedListener(watcher);
        etAddress.addTextChangedListener(watcher);

        btnTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime();
            }
        });

        findViewById(R.id.btn_gps).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchLocation();
            }
        });

        rgMode.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                if (restoring) {
                    return;
                }
                boolean fixed = checkedId == R.id.rb_fixed;
                rowFixed.setVisibility(fixed ? View.VISIBLE : View.GONE);
                rowRandom.setVisibility(fixed ? View.GONE : View.VISIBLE);
                cfg.advanceMode = fixed ? 0 : 1;
                saveConfig();
            }
        });

        findViewById(R.id.btn_start).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startProcess();
            }
        });

        View btnReset = findViewById(R.id.btn_reset);
        if (btnReset != null) {
            btnReset.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirmReset();
                }
            });
        }

        preview.setOnPositionChanged(new PreviewView.OnPositionChanged() {
            @Override
            public void onPositionChanged(int block, float xRatio, float yRatio) {
                if (block == PreviewView.BLOCK_CUSTOM) {
                    cfg.customX = xRatio;
                    cfg.customY = yRatio;
                } else {
                    cfg.xRatio = xRatio;
                    cfg.yRatio = yRatio;
                }
                saveConfig();
            }
        });
    }

    private void setPos(float x, float y) {
        cfg.xRatio = x;
        cfg.yRatio = y;
        preview.invalidate();
        saveConfig();
    }

    private void pickImages() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            toast("这台机器上没有可用的文件选择器");
        }
    }

    private void pickTime() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(cfg.startTime);
        DatePickerDialog d1 = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, final int year, final int month, final int day) {
                Calendar base = Calendar.getInstance();
                base.setTimeInMillis(cfg.startTime);
                TimePickerDialog d2 = new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view2, int hour, int minute) {
                        Calendar pick = Calendar.getInstance();
                        pick.set(year, month, day, hour, minute, 0);
                        pick.set(Calendar.MILLISECOND, 0);
                        cfg.startTime = pick.getTimeInMillis();
                        updateTimeButton();
                        preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
                        saveConfig();
                    }
                }, base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), true);
                d2.show();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d1.show();
    }

    private void updateTimeButton() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        btnTime.setText(f.format(new Date(cfg.startTime)));
    }

    private void fetchLocation() {
        if (!LocationHelper.hasPermission(this)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC_PERM);
            return;
        }
        toast("正在定位，等一下…");
        LocationHelper.request(this, new LocationHelper.Callback() {
            @Override
            public void onResult(double lat, double lon, String address) {
                cfg.latitude = lat;
                cfg.longitude = lon;
                etAddress.setText(address);
                etAddress.setSelection(etAddress.getText().length());
                saveConfig();
                toast("定位到了：" + address);
            }

            @Override
            public void onError(String message) {
                toast(message);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (requestCode == REQ_LOC_PERM) {
            if (ok) {
                fetchLocation();
            } else {
                toast("没给定位权限，手填地名也一样能用");
            }
        } else if (requestCode == REQ_STORE_PERM) {
            if (ok && pendingAfterStoragePerm) {
                pendingAfterStoragePerm = false;
                startProcess();
            } else {
                toast("没给存储权限，存不进相册");
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null) {
            return;
        }
        List<Uri> picked = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri u = clip.getItemAt(i).getUri();
                if (u != null) {
                    picked.add(u);
                }
            }
        } else if (data.getData() != null) {
            picked.add(data.getData());
        }
        for (Uri u : picked) {
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {
            }
            if (!uris.contains(u)) {
                uris.add(u);
                names.add(ImageProcessor.displayName(this, u));
            }
        }
        tvCount.setText(uris.size() + " 张");
        loadThumbs();
        loadPreview();
    }

    private void loadThumbs() {
        thumbRow.removeAllViews();
        final int size = dp(60);
        for (int i = 0; i < uris.size(); i++) {
            final ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.rightMargin = dp(8);
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setClipToOutline(true);
            final int radius = dp(10);
            iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(radius);
            d.setColor(0xFF202634);
            iv.setBackground(d);
            iv.setClipToOutline(true);
            thumbRow.addView(iv);

            final Uri u = uris.get(i);
            final int idx = i;
            io.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        final Bitmap bm = ImageProcessor.decodePreview(MainActivity.this, u, 220);
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (idx < thumbRow.getChildCount()) {
                                    ((ImageView) thumbRow.getChildAt(idx)).setImageBitmap(bm);
                                }
                            }
                        });
                    } catch (Exception ignored) {
                    }
                }
            });
        }
    }

    private void loadPreview() {
        if (uris.isEmpty()) {
            preview.setBitmap(null);
            return;
        }
        final Uri u = uris.get(0);
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final Bitmap bm = ImageProcessor.decodePreview(MainActivity.this, u, 1400);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            preview.setBitmap(bm);
                        }
                    });
                } catch (Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            toast("这张图读不出来，换一张试试");
                        }
                    });
                }
            }
        });
        if (cbUseExif.isChecked()) {
            io.execute(new Runnable() {
                @Override
                public void run() {
                    final long t = ImageProcessor.readShootTime(MainActivity.this, u);
                    if (t > 0) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                cfg.startTime = t;
                                updateTimeButton();
                                preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
                                saveConfig();
                            }
                        });
                    }
                }
            });
        }
    }

    private void startProcess() {
        if (busy) {
            return;
        }
        if (uris.isEmpty()) {
            toast("先选几张图片");
            return;
        }
        if (Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingAfterStoragePerm = true;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORE_PERM);
            return;
        }
        if (cbUseExif.isChecked() && uris.size() > 0) {
            io.execute(new Runnable() {
                @Override
                public void run() {
                    final long t = ImageProcessor.readShootTime(MainActivity.this, uris.get(0));
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            applyStartTimeIfNeeded(t);
                            runBatch();
                        }
                    });
                }
            });
            return;
        }
        runBatch();
    }

    private void applyStartTimeIfNeeded(long shootTime) {
        if (cbUseExif.isChecked() && shootTime > 0) {
            cfg.startTime = shootTime;
            updateTimeButton();
            preview.setTimeText(ImageProcessor.formatTime(cfg.timePattern, cfg.startTime));
            saveConfig();
        }
    }

    private void runBatch() {
        syncConfig();
        final WatermarkConfig snap = cfg.copy();
        final List<Uri> list = new ArrayList<>(uris);
        final List<String> nameList = new ArrayList<>(names);
        final Set<String> usedNames = new HashSet<>();
        final int total = list.size();

        busy = true;
        progressBox.setVisibility(View.VISIBLE);
        progress.setMax(total);
        progress.setProgress(0);
        tvProgress.setText("0 / " + total);

        new Thread(new Runnable() {
            @Override
            public void run() {
                int ok = 0;
                final List<String> failed = new ArrayList<>();
                Uri lastUri = null;
                long t = snap.startTime;
                for (int i = 0; i < total; i++) {
                    final int idx = i;
                    try {
                        Uri out = ImageProcessor.process(MainActivity.this, list.get(i), snap, t, i,
                                nameList.get(i), usedNames);
                        ok++;
                        lastUri = out;
                    } catch (Exception e) {
                        failed.add(nameList.get(i));
                    }
                    // 递增下一张的时间（随机模式结果严格落在用户设定区间内）
                    int step = WatermarkConfig.nextStepMinutes(
                            snap.advanceMode, snap.stepMinutes, snap.randMin, snap.randMax, random);
                    t += step * 60000L;
                    final int done = i + 1;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            progress.setProgress(done);
                            tvProgress.setText(done + " / " + total);
                        }
                    });
                }
                final int okCount = ok;
                final Uri last = lastUri;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        progressBox.setVisibility(View.GONE);
                        showResult(okCount, failed, last);
                    }
                });
            }
        }, "wm-batch").start();
    }

    private void showResult(int ok, List<String> failed, final Uri last) {
        StringBuilder msg = new StringBuilder();
        msg.append("成功 ").append(ok).append(" 张");
        if (!failed.isEmpty()) {
            msg.append("，失败 ").append(failed.size()).append(" 张");
            msg.append("\n\n失败：");
            for (int i = 0; i < Math.min(failed.size(), 5); i++) {
                msg.append("\n· ").append(failed.get(i));
            }
            if (failed.size() > 5) {
                msg.append("\n…");
            }
        }
        msg.append("\n\n成品在相册「水印工坊」文件夹里，原图没动。");
        msg.append("\n文件名按改后的时间命名，例如 20261220_153308.jpg。");
        if (cfg.gpsJitter && cfg.gpsJitterMeters > 0) {
            msg.append("\nGPS 每张都在 ±").append(cfg.gpsJitterMeters).append(" 米内随机偏移。");
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(ok > 0 ? "处理完成" : "没成功");
        b.setMessage(msg.toString());
        b.setPositiveButton("知道了", null);
        if (last != null && "content".equals(last.getScheme())) {
            b.setNeutralButton("看最后一张", new android.content.DialogInterface.OnClickListener() {
                @Override
                public void onClick(android.content.DialogInterface d, int which) {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW);
                        i.setDataAndType(last, "image/*");
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(i);
                    } catch (Exception e) {
                        toast("没有能打开图片的相册应用");
                    }
                }
            });
        }
        b.show();
    }

    private void syncConfig() {
        cfg.timePattern = etPattern.getText().toString();
        cfg.address = etAddress.getText().toString();
        cfg.customText = etCustom.getText().toString();
        cfg.gpsJitter = cbJitter.isChecked();
        cfg.gpsJitterMeters = sbJitter.getProgress();
        cfg.stroke = cbStroke.isChecked();
        cfg.shadow = cbStroke.isChecked();
        cfg.writeExif = swExif.isChecked();
        useExif = cbUseExif.isChecked();
        cfg.advanceMode = rgMode.getCheckedRadioButtonId() == R.id.rb_random ? 1 : 0;
        cfg.stepMinutes = intOf(etStep, 10);
        cfg.randMin = intOf(etRandMin, 4);
        cfg.randMax = intOf(etRandMax, 8);
        if (cfg.randMax < cfg.randMin) {
            int tmp = cfg.randMax;
            cfg.randMax = cfg.randMin;
            cfg.randMin = tmp;
            etRandMin.setText(String.valueOf(cfg.randMin));
            etRandMax.setText(String.valueOf(cfg.randMax));
        }
        saveConfig();
    }

    private int intOf(EditText et, int def) {
        try {
            String s = et.getText().toString().trim();
            if (s.length() == 0) {
                return def;
            }
            return Integer.parseInt(s);
        } catch (Exception e) {
            return def;
        }
    }

    private void toast(String s) {
        Toast t = Toast.makeText(this, s, Toast.LENGTH_SHORT);
        t.setGravity(Gravity.BOTTOM, 0, dp(80));
        t.show();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (!restoring) {
            syncConfig();
            saveConfig();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}

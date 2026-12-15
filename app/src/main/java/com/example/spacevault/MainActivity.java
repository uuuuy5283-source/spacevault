package com.example.spacevault;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_ADMIN = 1001;
    private static final int REQ_PROVISION = 1002;
    private static final int REQ_PICK_APK = 1003;

    private DevicePolicyManager dpm;
    private ComponentName admin;
    private TextView status;
    private LinearLayout list;
    private int space;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        admin = new ComponentName(this, AdminReceiver.class);
        space = getIntent().getIntExtra("space", 0);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        scroll.addView(root);

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, 0, 0, dp(12));
        root.addView(status);

        root.addView(button("تهيئة المساحة المخفية", new View.OnClickListener() {
            @Override public void onClick(View v) { startSetup(); }
        }));
        root.addView(button("أضف تطبيق (ملف APK) للمساحة", new View.OnClickListener() {
            @Override public void onClick(View v) { pickApk(); }
        }));
        root.addView(button("كلمات السر والمساحات", new View.OnClickListener() {
            @Override public void onClick(View v) { managePins(); }
        }));
        root.addView(button("شكل الآلة الحاسبة", new View.OnClickListener() {
            @Override public void onClick(View v) { chooseTheme(); }
        }));

        TextView hint = new TextView(this);
        hint.setTextSize(13);
        hint.setText("كل كلمة سر بتفتح مساحتها. التطبيقات اللي بتعلّم عليها هنا هي اللي بتظهر جوّه المساحة دي بس.");
        hint.setPadding(0, dp(8), 0, dp(16));
        root.addView(hint);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        setContentView(scroll);
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        return b;
    }

    private boolean isProfileOwner() {
        return dpm.isProfileOwnerApp(getPackageName());
    }

    private void startSetup() {
        if (isProfileOwner()) {
            toast("إنت أصلاً مدير المساحة دي");
            return;
        }
        if (!dpm.isAdminActive(admin)) {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "محتاج الصلاحية دي عشان ينشئ مساحة معزولة على الموبايل");
            startActivityForResult(i, REQ_ADMIN);
            return;
        }
        Intent i = new Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);
        i.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin);
        i.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, true);
        if (getPackageManager().resolveActivity(i, 0) == null) {
            toast("الموبايل ده مش بيدعم إنشاء بروفايل شغل");
            return;
        }
        try {
            startActivityForResult(i, REQ_PROVISION);
        } catch (Exception e) {
            toast("مش قدر ينشئ المساحة: " + e.getMessage());
        }
    }

    private void pickApk() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("application/vnd.android.package-archive");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_PICK_APK);
        } catch (Exception e) {
            toast("مفيش تطبيق بيفتح الملفات");
        }
    }

    private void installApk(Uri uri) {
        Intent i = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        i.setData(uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
        i.putExtra(Intent.EXTRA_RETURN_RESULT, true);
        try {
            startActivity(i);
        } catch (Exception e) {
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, "application/vnd.android.package-archive");
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try { startActivity(view); } catch (Exception e2) {
                toast("مش قدر يفتح المُثبّت: " + e2.getMessage());
            }
        }
    }

    private void refresh() {
        list.removeAllViews();
        boolean owner = isProfileOwner();

        if (owner) {
            status.setText(Vault.spaceName(this, space) + " — مدير المساحة. اللي بتعلّم عليه هنا بيقدر يتخفي ويتجمّد.");
            buildSpaceList();
        } else {
            status.setText(dpm.isAdminActive(admin)
                    ? "المساحة مش متعملة لسه. اضغط «تهيئة المساحة المخفية»."
                    : "لسه محتاج تفعّل صلاحية إدارة الجهاز عشان تعمل المساحة.");
            buildPersonalList();
        }
    }

    private List<ApplicationInfo> userApps() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> all = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<ApplicationInfo> out = new ArrayList<>();
        for (ApplicationInfo ai : all) {
            if (ai.packageName.equals(getPackageName())) continue;
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            out.add(ai);
        }
        Collections.sort(out, new Comparator<ApplicationInfo>() {
            @Override public int compare(ApplicationInfo a, ApplicationInfo b) {
                return labelOf(a).compareToIgnoreCase(labelOf(b));
            }
        });
        return out;
    }

    private String labelOf(ApplicationInfo ai) {
        CharSequence l = ai.loadLabel(getPackageManager());
        return TextUtils.isEmpty(l) ? ai.packageName : l.toString();
    }

    private void buildSpaceList() {
        for (final ApplicationInfo ai : userApps()) {
            if (Vault.spaceOfApp(this, ai.packageName) != space) continue;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            TextView name = new TextView(this);
            name.setText(labelOf(ai));
            name.setTextSize(15);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            boolean hidden = false;
            try { hidden = dpm.isApplicationHidden(admin, ai.packageName); } catch (Exception ignored) { }

            final boolean currentlyHidden = hidden;
            Button toggle = new Button(this);
            toggle.setText(hidden ? "إظهار" : "إخفاء وتجميد");
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { setHidden(ai.packageName, !currentlyHidden); }
            });
            row.addView(toggle);

            list.addView(row);
        }

        for (final ApplicationInfo ai : userApps()) {
            if (Vault.spaceOfApp(this, ai.packageName) == space) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            TextView name = new TextView(this);
            name.setText(labelOf(ai));
            name.setTextSize(15);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            Button add = new Button(this);
            add.setText("ضيف للمساحة");
            add.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Vault.setSpaceOfApp(MainActivity.this, ai.packageName, space);
                    refresh();
                }
            });
            row.addView(add);
            list.addView(row);
        }

        if (list.getChildCount() == 0) {
            TextView empty = new TextView(this);
            empty.setText("مفيش تطبيقات لسه. ضيف ملف APK من فوق.");
            list.addView(empty);
        }
    }

    private void buildPersonalList() {
        for (final ApplicationInfo ai : userApps()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            TextView name = new TextView(this);
            name.setText(labelOf(ai));
            name.setTextSize(15);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            Button del = new Button(this);
            del.setText("امسح");
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_DELETE);
                    i.setData(Uri.parse("package:" + ai.packageName));
                    try { startActivity(i); } catch (Exception e) { toast("مش قدر يفتح شاشة المسح"); }
                }
            });
            row.addView(del);
            list.addView(row);
        }
    }

    private void setHidden(String pkg, boolean hide) {
        try {
            dpm.setPackagesSuspended(admin, new String[]{pkg}, hide);
            dpm.setApplicationHidden(admin, pkg, hide);
            toast(hide ? "اتخفي واتجمّد" : "رجع ظاهر");
        } catch (Exception e) {
            toast("مش نافع: " + e.getMessage());
        }
        refresh();
    }

    private void managePins() {
        final List<String> pins = Vault.pins(this);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pins.size(); i++) {
            sb.append(i + 1).append(") ").append(pins.get(i))
                    .append("  →  ").append(Vault.spaceName(this, i)).append("\n");
        }
        if (pins.isEmpty()) sb.append("مفيش كلمات سر لسه.\n");

        new AlertDialog.Builder(this)
                .setTitle("كلمات السر")
                .setMessage(sb.toString())
                .setPositiveButton("ضيف كلمة سر", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { addPinDialog(); }
                })
                .setNeutralButton("امسح واحدة", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { removePinDialog(); }
                })
                .setNegativeButton("تمام", null)
                .show();
    }

    private void addPinDialog() {
        final android.widget.EditText et = new android.widget.EditText(this);
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        et.setHint("4 أرقام أو أكتر");
        new AlertDialog.Builder(this)
                .setTitle("كلمة سر جديدة")
                .setView(et)
                .setPositiveButton("احفظ", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String val = et.getText().toString().trim();
                        if (Vault.addPin(MainActivity.this, val)) {
                            toast("اتحفظت. افتحها بكتابتها في الآلة الحاسبة");
                        } else {
                            toast("لازم 4 أرقام على الأقل ومتكونش مكررة");
                        }
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void removePinDialog() {
        final List<String> pins = Vault.pins(this);
        if (pins.size() <= 1) {
            toast("لازم تفضل كلمة سر واحدة على الأقل");
            return;
        }
        final String[] arr = pins.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("امسح كلمة سر")
                .setItems(arr, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (Vault.removePin(MainActivity.this, arr[which])) toast("اتمسحت");
                        else toast("مش هينفع تمسحها");
                    }
                })
                .show();
    }

    private void chooseTheme() {
        final String[] names = new String[5];
        for (int i = 0; i < 5; i++) names[i] = Vault.themeName(i);
        new AlertDialog.Builder(this)
                .setTitle("شكل الآلة الحاسبة")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Vault.setTheme(MainActivity.this, which);
                        toast("الشكل اتغير لـ " + names[which]);
                    }
                })
                .show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_ADMIN) {
            if (dpm.isAdminActive(admin)) startSetup();
            return;
        }
        if (req == REQ_PROVISION) {
            toast("خلصت التهيئة. افتح التطبيق من تبويب Work.");
            refresh();
            return;
        }
        if (req == REQ_PICK_APK && res == RESULT_OK && data != null && data.getData() != null) {
            installApk(data.getData());
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}

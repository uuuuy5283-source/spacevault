package com.example.spacevault;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DecimalFormat;
import java.util.List;

public class CalculatorActivity extends Activity {

    private TextView display;
    private StringBuilder expr = new StringBuilder();
    private int[] colors;

    private static final String[][] KEYS = {
            {"C", "⌫", "%", "÷"},
            {"7", "8", "9", "×"},
            {"4", "5", "6", "−"},
            {"1", "2", "3", "+"},
            {"0", ".", "="}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        colors = Vault.colors(Vault.theme(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(colors[0]);
        root.setPadding(dp(16), dp(48), dp(16), dp(24));

        display = new TextView(this);
        display.setTextColor(colors[2]);
        display.setTextSize(56);
        display.setGravity(Gravity.END | Gravity.BOTTOM);
        display.setSingleLine(true);
        display.setEllipsize(TextUtils.TruncateAt.START);
        root.addView(display, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 2f));

        for (String[] row : KEYS) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            for (final String key : row) {
                Button b = new Button(this);
                b.setText(key);
                b.setTextSize(26);
                b.setTextColor(colors[2]);
                b.setBackgroundColor(colors[1]);
                b.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.MATCH_PARENT, 1f));
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { onKey(key); }
                });
                r.addView(b);
            }
            root.addView(r);
        }

        setContentView(root);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void onKey(String key) {
        switch (key) {
            case "C":
                expr.setLength(0);
                break;
            case "⌫":
                if (expr.length() > 0) expr.deleteCharAt(expr.length() - 1);
                break;
            case "=":
                handleEquals();
                return;
            case "÷": case "×": case "+": case "−":
                if (expr.length() == 0) return;
                char lastChar = expr.charAt(expr.length() - 1);
                if ("÷×+−".indexOf(lastChar) >= 0) {
                    expr.setLength(expr.length() - 1);
                }
                expr.append(key);
                break;
            default:
                expr.append(key);
        }
        display.setText(pretty(expr.toString()));
    }

    private void handleEquals() {
        String raw = expr.toString().trim();
        List<String> pins = Vault.pins(this);
        int space = pins.indexOf(raw);
        if (space >= 0) {
            openSpace(space);
            return;
        }
        if (pins.isEmpty() && raw.matches("[0-9]{4,12}")) {
            askToSetPin(raw);
            return;
        }
        String r = evaluate(raw);
        expr.setLength(0);
        expr.append(r);
        display.setText(r);
    }

    private void askToSetPin(final String pin) {
        new AlertDialog.Builder(this)
                .setTitle("تعيين كلمة السر")
                .setMessage("تحب تخلّي «" + pin + "» كلمة سر المساحة الأولى؟")
                .setPositiveButton("أيوه", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Vault.addPin(CalculatorActivity.this, pin);
                        expr.setLength(0);
                        display.setText("");
                        openSpace(0);
                    }
                })
                .setNegativeButton("لأ", null)
                .show();
    }

    private void openSpace(int space) {
        expr.setLength(0);
        display.setText("");
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("space", space);
        startActivity(i);
    }

    private String pretty(String s) {
        return s.replace("÷", " / ").replace("×", " × ")
                .replace("+", " + ").replace("−", " − ");
    }

    private String evaluate(String raw) {
        if (raw == null) return "0";
        String s = raw.replace("−", "-").replace("×", "*").replace("÷", "/").replace("%", "").trim();
        if (s.isEmpty()) return "0";
        try {
            double v = new Parser(s).parse();
            if (Double.isNaN(v) || Double.isInfinite(v)) return "خطأ";
            if (v == Math.rint(v) && Math.abs(v) < 1e15) {
                return String.valueOf((long) v);
            }
            return new DecimalFormat("#,##0.######").format(v).replace(",", "");
        } catch (Exception e) {
            return "خطأ";
        }
    }

    private static class Parser {
        private final String s;
        private int i = 0;

        Parser(String s) { this.s = s; }

        double parse() {
            double v = term();
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == '+') { i++; v += term(); }
                else if (c == '-') { i++; v -= term(); }
                else if (c == ' ') { i++; }
                else break;
            }
            return v;
        }

        double term() {
            double v = factor();
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == '*') { i++; v *= factor(); }
                else if (c == '/') {
                    i++;
                    double d = factor();
                    if (d == 0) throw new ArithmeticException();
                    v /= d;
                }
                else if (c == ' ') { i++; }
                else break;
            }
            return v;
        }

        double factor() {
            while (i < s.length() && s.charAt(i) == ' ') i++;
            int start = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            if (start == i) throw new NumberFormatException();
            return Double.parseDouble(s.substring(start, i));
        }
    }
}

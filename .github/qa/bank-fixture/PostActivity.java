package ru.vtb24.mobilebanking.android;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Bundle;

public class PostActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("qa", "Synthetic bank QA", NotificationManager.IMPORTANCE_DEFAULT));
        String item = getIntent().getStringExtra("scenario");
        if ("clear".equals(item)) { nm.cancelAll(); finish(); return; }
        int id;
        String body;
        String title = "Synthetic alert";
        if ("otp".equals(item)) { id = 2; body = "Код 1234. Покупка 900 ₽. Никому не сообщайте"; }
        else if ("merchant".equals(item)) { id = 5; title = "Магазин Тест"; body = "Покупка на 700,5 ₽, счет карты *1234\nДоступно 1 290,00 ₽"; }
        else if ("manual".equals(item)) { id = 3; body = "Purchase card 4582 75 RUB at MarketTwo"; }
        else if ("unknown".equals(item)) { id = 4; body = "Purchase card 9999 20 RUB at Unknown"; }
        else { id = 1; body = "Purchase card 4582 250 RUB at Market. Balance 700 RUB"; }
        nm.notify(id, new Notification.Builder(this, "qa").setSmallIcon(android.R.drawable.ic_dialog_info)
          .setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).build());
        finish();
    }
}

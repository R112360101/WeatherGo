package com.example.weathergo;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;

public class FavoriteActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private CollectionReference favoritesRef;

    private ListView listFavorites;
    private TextView tvStatus;

    private ArrayAdapter<String> favoriteAdapter;

    private final ArrayList<String> favorites =
            new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_favorite);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());

                    int padding = (int) (20 *
                            getResources().getDisplayMetrics().density);

                    v.setPadding(
                            padding + bars.left,
                            padding + bars.top,
                            padding + bars.right,
                            padding + bars.bottom);

                    return insets;
                });

        listFavorites = findViewById(R.id.listFavorites);
        tvStatus = findViewById(R.id.tvStatus);

        Button btnBack = findViewById(R.id.btnBack);

        // 初始化 Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // 收藏城市列表
        favoriteAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                favorites);

        listFavorites.setAdapter(favoriteAdapter);

        btnBack.setOnClickListener(v -> finish());

        // 點擊城市，詢問是否刪除
        listFavorites.setOnItemClickListener(
                (parent, view, position, id) -> {

                    String city = favorites.get(position);

                    new AlertDialog.Builder(this)
                            .setTitle("刪除收藏")
                            .setMessage("確定移除 " + city + "？")
                            .setPositiveButton(
                                    "刪除",
                                    (dialog, which) ->
                                            deleteFavorite(city))
                            .setNegativeButton("取消", null)
                            .show();
                });

        connectFirebase();
    }

    // Firebase 匿名登入
    private void connectFirebase() {

        if (auth.getCurrentUser() != null) {

            initializeDatabase();

        } else {

            auth.signInAnonymously()
                    .addOnSuccessListener(this, result -> initializeDatabase())
                    .addOnFailureListener(this, e -> {

                        tvStatus.setText("Firebase 登入失敗");

                        Toast.makeText(
                                this,
                                e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });
        }
    }

    // 建立使用者專屬資料庫路徑
    private void initializeDatabase() {

        if (auth.getCurrentUser() == null) {
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        favoritesRef = db.collection("users")
                .document(uid)
                .collection("favorites");

        tvStatus.setText("Firebase 已連線");

        loadFavorites();
    }

    // 讀取收藏城市
    private void loadFavorites() {

        if (favoritesRef == null) {
            return;
        }

        favoritesRef.get()
                .addOnSuccessListener(this, query -> {

                    favorites.clear();

                    for (QueryDocumentSnapshot document : query) {

                        String city = document.getString("city");

                        if (city != null) {
                            favorites.add(city);
                        }
                    }

                    favoriteAdapter.notifyDataSetChanged();

                    tvStatus.setText(
                            "目前收藏 " + favorites.size() + " 個城市");

                })
                .addOnFailureListener(this, e -> {

                    tvStatus.setText("收藏資料讀取失敗");

                    Toast.makeText(
                            this,
                            e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // 刪除收藏城市
    private void deleteFavorite(String city) {

        if (favoritesRef == null) {
            return;
        }

        favoritesRef.document(city)
                .delete()
                .addOnSuccessListener(this, unused -> {

                    Toast.makeText(
                            this,
                            "已移除 " + city,
                            Toast.LENGTH_SHORT
                    ).show();

                    loadFavorites();

                })
                .addOnFailureListener(this, e -> {

                    Toast.makeText(
                            this,
                            "刪除失敗：" + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}

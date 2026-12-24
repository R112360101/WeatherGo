package com.example.weathergo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FavoriteActivity extends AppCompatActivity {

    public static final String EXTRA_SELECTED_CITY = "selectedCity";

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private CollectionReference favoritesRef;

    private RecyclerView rvFavorites;
    private TextView tvStatus;
    private TextView tvEmpty;

    private FavoriteAdapter favoriteAdapter;
    private ItemTouchHelper itemTouchHelper;

    private final List<FavoriteCity> favorites = new ArrayList<>();
    private boolean isDragging = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        NightModeHelper.apply(this);
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_favorite);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                    int padding = (int) (20 * getResources().getDisplayMetrics().density);
                    v.setPadding(
                            padding + bars.left,
                            padding + bars.top,
                            padding + bars.right,
                            padding + bars.bottom);
                    return insets;
                });

        rvFavorites = findViewById(R.id.rvFavorites);
        tvStatus = findViewById(R.id.tvStatus);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnBack = findViewById(R.id.btnBack);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        favoriteAdapter = new FavoriteAdapter(favorites, new FavoriteAdapter.OnFavoriteInteractionListener() {
            @Override
            public void onItemClick(FavoriteCity item) {
                Intent data = new Intent();
                data.putExtra(EXTRA_SELECTED_CITY, item.city);
                setResult(RESULT_OK, data);
                finish();
            }

            @Override
            public void onItemLongClick(FavoriteCity item) {
                new AlertDialog.Builder(FavoriteActivity.this)
                        .setTitle("刪除收藏")
                        .setMessage("確定移除 " + item.city + "？")
                        .setPositiveButton("刪除", (dialog, which) -> deleteFavorite(item.city))
                        .setNegativeButton("取消", null)
                        .show();
            }

            @Override
            public void onStartDrag(RecyclerView.ViewHolder viewHolder) {
                if (itemTouchHelper != null) {
                    itemTouchHelper.startDrag(viewHolder);
                }
            }
        });

        rvFavorites.setLayoutManager(new LinearLayoutManager(this));
        rvFavorites.setAdapter(favoriteAdapter);

        // 停用長按拖曳，避免與「長按刪除」手勢衝突；改由右側上下括號圖示啟動拖曳
        ItemTouchHelper.SimpleCallback dragCallback = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {

            @Override
            public boolean isLongPressDragEnabled() {
                return false;
            }

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) {
                    return false;
                }
                isDragging = true;
                favoriteAdapter.moveItem(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // 不使用滑動刪除
            }

            @Override
            public void clearView(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(recyclerView, viewHolder);
                if (isDragging) {
                    isDragging = false;
                    favoriteAdapter.refreshOrderBadges();
                    persistOrderToFirestore();
                }
            }
        };

        itemTouchHelper = new ItemTouchHelper(dragCallback);
        itemTouchHelper.attachToRecyclerView(rvFavorites);

        btnBack.setOnClickListener(v -> finish());

        connectFirebase();
    }

    private void connectFirebase() {
        if (auth.getCurrentUser() != null) {
            initializeDatabase();
        } else {
            auth.signInAnonymously()
                    .addOnSuccessListener(this, result -> initializeDatabase())
                    .addOnFailureListener(this, e -> {
                        tvStatus.setText("Firebase 登入失敗");
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        }
    }

    private void initializeDatabase() {
        if (auth.getCurrentUser() == null) {
            return;
        }
        String uid = auth.getCurrentUser().getUid();
        favoritesRef = db.collection("users")
                .document(uid)
                .collection("favorites");
        tvStatus.setText("Firebase 已連線");
        listenFavorites();
    }

    private void listenFavorites() {
        if (favoritesRef == null) {
            return;
        }
        favoritesRef.addSnapshotListener(this, (snapshots, e) -> {
            if (e != null) {
                tvStatus.setText("收藏資料讀取失敗");
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
            if (snapshots == null || isDragging) {
                return;
            }

            List<FavoriteCity> loaded = new ArrayList<>();
            for (QueryDocumentSnapshot document : snapshots) {
                FavoriteCity fav = FavoriteCity.fromDocument(document);
                if (fav != null) {
                    loaded.add(fav);
                }
            }
            FavoriteCity.sortList(loaded);

            favorites.clear();
            favorites.addAll(loaded);
            favoriteAdapter.refreshOrderBadges();
            updateStatusAndEmptyState();
        });
    }

    private void updateStatusAndEmptyState() {
        tvStatus.setText("目前收藏 " + favorites.size() + " 個城市");
        boolean isEmpty = favorites.isEmpty();
        tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvFavorites.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private void persistOrderToFirestore() {
        if (favoritesRef == null || favorites.isEmpty()) {
            return;
        }
        WriteBatch batch = db.batch();
        for (int i = 0; i < favorites.size(); i++) {
            FavoriteCity item = favorites.get(i);
            item.order = i;
            Map<String, Object> updates = new HashMap<>();
            updates.put("city", item.city);
            updates.put("order", i);
            batch.set(favoritesRef.document(item.city), updates, SetOptions.merge());
        }
        batch.commit()
                .addOnSuccessListener(this, unused ->
                        Toast.makeText(this, "已更新收藏排序", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(this, e ->
                        Toast.makeText(this, "排序儲存失敗：" + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void deleteFavorite(String city) {
        if (favoritesRef == null) {
            return;
        }
        favoritesRef.document(city)
                .delete()
                .addOnSuccessListener(this, unused -> {
                    Toast.makeText(this, "已移除 " + city, Toast.LENGTH_SHORT).show();
                    // 重新整理剩餘項目的排序索引
                    List<FavoriteCity> remaining = new ArrayList<>();
                    for (FavoriteCity fav : favorites) {
                        if (!fav.city.equals(city)) {
                            remaining.add(fav);
                        }
                    }
                    if (!remaining.isEmpty()) {
                        WriteBatch batch = db.batch();
                        for (int i = 0; i < remaining.size(); i++) {
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("order", i);
                            batch.set(favoritesRef.document(remaining.get(i).city), updates, SetOptions.merge());
                        }
                        batch.commit();
                    }
                })
                .addOnFailureListener(this, e ->
                        Toast.makeText(this, "刪除失敗：" + e.getMessage(), Toast.LENGTH_LONG).show());
    }
}

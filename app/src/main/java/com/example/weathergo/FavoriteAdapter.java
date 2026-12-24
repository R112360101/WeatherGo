package com.example.weathergo;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Collections;
import java.util.List;

/**
 * 收藏城市列表 Adapter：支援點擊跳轉、長按刪除與右側把手拖曳排序。
 */
public class FavoriteAdapter extends RecyclerView.Adapter<FavoriteAdapter.ViewHolder> {

    public interface OnFavoriteInteractionListener {
        void onItemClick(FavoriteCity item);
        void onItemLongClick(FavoriteCity item);
        void onStartDrag(RecyclerView.ViewHolder viewHolder);
    }

    private final List<FavoriteCity> items;
    private final OnFavoriteInteractionListener listener;

    public FavoriteAdapter(List<FavoriteCity> items, OnFavoriteInteractionListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_favorite_city, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FavoriteCity item = items.get(position);
        int rank = position + 1;

        holder.tvOrderBadge.setText(String.valueOf(rank));
        holder.tvCityName.setText(item.city);
        if (position == 0) {
            holder.tvOrderHint.setText("主畫面左滑第 1 個城市（最優先）");
        } else {
            holder.tvOrderHint.setText("主畫面左滑第 " + rank + " 個城市");
        }

        holder.itemView.setOnClickListener(v -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (adapterPos != RecyclerView.NO_POSITION && listener != null) {
                listener.onItemClick(items.get(adapterPos));
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (adapterPos != RecyclerView.NO_POSITION && listener != null) {
                listener.onItemLongClick(items.get(adapterPos));
                return true;
            }
            return false;
        });

        holder.ivDragHandle.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && listener != null) {
                listener.onStartDrag(holder);
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public void moveItem(int fromPosition, int toPosition) {
        if (fromPosition < 0 || toPosition < 0
                || fromPosition >= items.size() || toPosition >= items.size()) {
            return;
        }
        if (fromPosition < toPosition) {
            for (int i = fromPosition; i < toPosition; i++) {
                Collections.swap(items, i, i + 1);
            }
        } else {
            for (int i = fromPosition; i > toPosition; i--) {
                Collections.swap(items, i, i - 1);
            }
        }
        notifyItemMoved(fromPosition, toPosition);
    }

    @SuppressLint("NotifyDataSetChanged")
    public void refreshOrderBadges() {
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvOrderBadge;
        final TextView tvCityName;
        final TextView tvOrderHint;
        final ImageView ivDragHandle;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvOrderBadge = itemView.findViewById(R.id.tvOrderBadge);
            tvCityName = itemView.findViewById(R.id.tvCityName);
            tvOrderHint = itemView.findViewById(R.id.tvOrderHint);
            ivDragHandle = itemView.findViewById(R.id.ivDragHandle);
        }
    }
}

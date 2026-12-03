package com.example.teamtrack.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.R;
import com.example.teamtrack.model.User;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying project team members and optional owner removal controls.
 */
public class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.MemberViewHolder> {

    public interface OnRemoveMemberListener {
        void onRemoveMember(User member);
    }

    private final List<User> members = new ArrayList<>();
    private String ownerId = "";
    private boolean canManageMembers = false;
    private final OnRemoveMemberListener removeListener;

    public MemberAdapter(OnRemoveMemberListener removeListener) {
        this.removeListener = removeListener;
    }

    public void updateData(List<User> newMembers, String ownerId, boolean canManageMembers) {
        members.clear();
        if (newMembers != null) {
            members.addAll(newMembers);
        }
        this.ownerId = ownerId != null ? ownerId : "";
        this.canManageMembers = canManageMembers;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MemberViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_member, parent, false);
        return new MemberViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MemberViewHolder holder, int position) {
        User member = members.get(position);
        boolean isOwner = ownerId.equals(member.getUid());
        holder.bind(member, isOwner, canManageMembers && !isOwner, removeListener);
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    static class MemberViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvInitials;
        private final TextView tvName;
        private final TextView tvOwnerBadge;
        private final TextView tvSubtitle;
        private final ImageButton btnRemove;

        MemberViewHolder(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvMemberInitials);
            tvName = itemView.findViewById(R.id.tvMemberName);
            tvOwnerBadge = itemView.findViewById(R.id.tvOwnerBadge);
            tvSubtitle = itemView.findViewById(R.id.tvMemberSubtitle);
            btnRemove = itemView.findViewById(R.id.btnRemoveMember);
        }

        void bind(
                User user,
                boolean isOwner,
                boolean showRemove,
                OnRemoveMemberListener listener
        ) {
            tvInitials.setText(user.getInitials());
            tvName.setText(user.getName().isEmpty() ? "Team Member" : user.getName());
            tvOwnerBadge.setVisibility(isOwner ? View.VISIBLE : View.GONE);

            String studentId = user.getStudentId();
            String email = user.getEmail();
            if (!studentId.isEmpty() && !email.isEmpty()) {
                tvSubtitle.setText(studentId + " · " + email);
            } else {
                tvSubtitle.setText(!email.isEmpty() ? email : studentId);
            }

            btnRemove.setVisibility(showRemove ? View.VISIBLE : View.GONE);
            btnRemove.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onRemoveMember(user);
                }
            });
        }
    }
}

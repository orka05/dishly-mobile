package com.dishly.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.domain.model.Profile;
import com.dishly.ui.auth.PasswordDialog;
import com.dishly.ui.common.FormDialog;

public final class EditProfileDialog extends FormDialog {
    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> new ViewModelProvider(this)
                    .get(EditProfileViewModel.class)
                    .selectPhoto(requireContext().getApplicationContext().getContentResolver(), uri));

    public EditProfileDialog() {
        super(R.layout.dialog_edit_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        ProfileViewModel parent = new ViewModelProvider(requireParentFragment()).get(ProfileViewModel.class);
        EditProfileViewModel model = new ViewModelProvider(this).get(EditProfileViewModel.class);
        TextView username = view.findViewById(R.id.edit_username);
        EditText location = view.findViewById(R.id.edit_location);
        EditText bio = view.findViewById(R.id.edit_bio);
        ImageView photo = view.findViewById(R.id.profile_photo);
        setup(view, R.string.profile_edit, R.string.profile_save, () -> model.save(parent.repository,
                location.getText().toString().trim(), bio.getText().toString().trim()));
        view.findViewById(R.id.change_photo).setOnClickListener(button -> picker.launch("image/*"));
        View remove = view.findViewById(R.id.remove_photo);
        remove.setOnClickListener(button -> model.removePhoto());
        view.findViewById(R.id.change_password)
                .setOnClickListener(button -> PasswordDialog.open(getChildFragmentManager(), null));
        if (model.original == null)
            model.original = parent.profile.getValue();
        Profile original = model.original;
        if (original == null) {
            dismiss();
            return;
        }
        username.setText(original.username);
        location.setText(original.location);
        bio.setText(original.bio);
        ((TextView) view.findViewById(R.id.profile_initial)).setText(original.initial());
        model.state.observe(getViewLifecycleOwner(), status -> {
            if (status == EditProfileViewModel.State.SAVED) {
                Toast.makeText(requireContext(), R.string.profile_saved, Toast.LENGTH_SHORT).show();
                dismiss();
                return;
            }
            showState(status == EditProfileViewModel.State.BUSY, model.error);
            byte[] bytes = model.photo == null ? original.photo : model.photo;
            boolean hasPhoto = !model.photoRemoved && (bytes != null || !original.photoUrl.isEmpty());
            remove.setVisibility(hasPhoto ? View.VISIBLE : View.GONE);
            if (hasPhoto) {
                Glide.with(this).load(bytes == null ? original.photoUrl : bytes).circleCrop().into(photo);
            } else {
                Glide.with(this).clear(photo);
                photo.setImageDrawable(null);
            }
        });
    }
}
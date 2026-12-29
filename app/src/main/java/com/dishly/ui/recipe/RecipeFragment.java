package com.dishly.ui.recipe;

import com.dishly.ui.common.PhotoCompressor;

import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.dishly.R;
import com.bumptech.glide.Glide;
import com.dishly.domain.model.Report.Target;
import com.dishly.domain.repository.RecipeRepository.Visibility;
import com.dishly.domain.model.Report.Type;
import com.dishly.ui.report.ReportBottomSheet;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.auth.AuthViewModel;
import com.dishly.domain.model.RecipeComment;
import com.dishly.ui.recipe.RecipeViewModel.SaveState;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.Executors;
import static com.dishly.ui.recipe.RecipePage.*;

public final class RecipeFragment extends Fragment {
    private RecipePage page;
    private AuthViewModel auth;
    private RecipeViewModel draft;
    private LinearLayout list, previews;
    private TextView mode, submit, cancel, sort, attach;
    private LinearLayout editor, stars;
    private TextView score;
    private EditText input;
    private List<RecipeComment> comments = Collections.emptyList();
    private final Map<ImageView, RecipeComment> portraits = new HashMap<>();
    private boolean sending, loading;
    private int generation;

    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || page == null)
                    return;
                loading = true;
                refresh();
                int current = generation;
                android.content.ContentResolver resolver = requireContext().getContentResolver();
                java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor();
                executor.execute(() -> {
                    byte[] result = null;
                    try {
                        result = PhotoCompressor.compress(resolver, uri);
                    } catch (Exception ignored) {
                        /* Report unreadable content on the UI thread. */ }
                    byte[] photo = result;
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                        if (current != generation)
                            return;
                        loading = false;
                        if (photo == null)
                            message("Could not load photo");
                        else
                            draft.photos.add(photo);
                        refresh();
                    });
                });
                executor.shutdown();
            });

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        auth = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        draft = new ViewModelProvider(this).get(RecipeViewModel.class);
        NavigationViewModel navigation = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        page = new RecipePage(requireContext(), navigation::back, navigation::openAccount, draft);
        page.authorLink.setOnClickListener(button -> {
            boolean mine = draft.recipe.authorId == null ? draft.recipe.author.equalsIgnoreCase(auth.username())
                    : draft.recipe.authorId.equals(auth.userId());
            if (mine)
                navigation.openAccount();
            else
                navigation.openAuthor(draft.recipe.authorId, draft.recipe.author);
        });
        reportMenu(page.reportCover, R.string.report_photo, Type.RECIPE_PHOTO);
        reportMenu(page.reportRecipe, R.string.report_recipe, Type.RECIPE);
        LinearLayout rating = page.card(page.body);
        LinearLayout title = page.row(rating);
        page.text(title, "Your rating", 18, INK, true);
        page.space(title);
        score = page.text(title, "", 14, ORANGE, true);
        stars = page.row(rating);
        stars.setGravity(Gravity.CENTER);
        stars.setBackground(page.box(0xfffff6e9));
        for (int i = 1; i <= 5; i++) {
            final int value = i;
            ImageView star = page.icon(stars, R.drawable.recipe_star, 52, 52);
            star.setLayoutParams(new LinearLayout.LayoutParams(0, page.dp(52), 1));
            star.setPadding(page.dp(9), page.dp(9), page.dp(9), page.dp(9));
            star.setContentDescription(getString(R.string.recipe_rate, value));
            star.setOnClickListener(v -> draft.rate(value));
        }
        showRating(0);
        LinearLayout heading = page.row(page.body);
        page.text(heading, "Discussion", 24, INK, true);
        page.space(heading);
        sort = page.action(heading, "", () -> {
            draft.newest = !draft.newest;
            render();
        });
        list = page.column(page.body);
        editor = page.card(page.body);
        addGap(editor);
        mode = page.text(editor, "", 16, INK, true);
        input = new EditText(requireContext());
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setHint("Write a comment...");
        input.setMinLines(2);
        input.setMaxLines(6);
        input.setFilters(new InputFilter[] { new InputFilter.LengthFilter(2000) });
        input.setText(draft.text);
        editor.addView(input, -1, -2);
        previews = page.row(editor);
        LinearLayout buttons = page.row(editor);
        attach = page.action(buttons, "Add photo", () -> picker.launch("image/*"));
        cancel = page.action(buttons, "Cancel", this::reset);
        page.space(buttons);
        submit = page.action(buttons, "Post", this::post);
        submit.setPadding(page.dp(16), 0, page.dp(16), 0);
        submit.setBackground(page.box(ORANGE));
        submit.setTextColor(0xffffffff);
        sending = draft.saveState.getValue() == SaveState.SAVING;
        refresh();
        render();
        return page.scroll;
    }

    private void showRating(int value) {
        score.setText(value == 0 ? getString(R.string.recipe_rate_hint)
                : getString(R.string.recipe_score, value));
        for (int i = 0; i < stars.getChildCount(); i++) {
            ImageView star = (ImageView) stars.getChildAt(i);
            star.setSelected(i + 1 == value);
            star.setColorFilter(i < value ? 0xffed9000 : 0xffd8cabe);
        }
    }

    private void addGap(View view) {
        ((LinearLayout.LayoutParams) view.getLayoutParams()).topMargin = page.dp(8);
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        draft.visibility.observe(getViewLifecycleOwner(), visibility -> {
            boolean available = visibility != null && visibility != Visibility.REMOVED;
            page.body.setVisibility(available ? View.VISIBLE : View.GONE);
            page.cover.setVisibility(visibility == Visibility.VISIBLE ? View.VISIBLE : View.GONE);
            page.unavailable.setVisibility(available ? View.GONE : View.VISIBLE);
            page.unavailable.setText(visibility == null ? R.string.recipe_unavailable : R.string.recipe_removed);
        });
        draft.avatarChanged.observe(getViewLifecycleOwner(), uid -> {
            for (Map.Entry<ImageView, RecipeComment> entry : portraits.entrySet())
                if (uid.equals(entry.getValue().uid))
                    bindAvatar(entry.getKey(), entry.getValue());
        });
        draft.ratings.observe(getViewLifecycleOwner(), summary -> {
            if (summary == null) {
                page.average.setText(com.dishly.R.string.recipe_unavailable);
                return;
            }
            showRating(summary.personalRating());
            page.average.setText(summary.average() == 0 ? getString(R.string.home_no_ratings)
                    : summary.display(Locale.getDefault()));
        });
        draft.comments.observe(getViewLifecycleOwner(), rows -> {
            if (rows == null) {
                comments = Collections.emptyList();
                placeEditor(null);
                list.removeAllViews();
                page.text(list, "Comments unavailable. Check Firestore permissions.", 15, MUTED, false);
                return;
            }
            comments = rows;
            render();
        });
        draft.favorite.observe(getViewLifecycleOwner(), selected -> {
            page.heart.setEnabled(selected != null);
            page.heart.setSelected(Boolean.TRUE.equals(selected));
            page.heart.setImageResource(page.heart.isSelected() ? R.drawable.recipe_heart_filled : R.drawable.recipe_heart);
        });
        draft.error.observe(getViewLifecycleOwner(), error -> {
            if (error == null)
                return;
            message(error);
            draft.error.setValue(null);
        });
        draft.deletedId.observe(getViewLifecycleOwner(), id -> {
            if (id == null)
                return;
            if (id.equals(draft.editing))
                reset();
            draft.deletedId.setValue(null);
        });
        draft.saveState.observe(getViewLifecycleOwner(), state -> {
            sending = state == SaveState.SAVING;
            if (state == SaveState.SAVED) {
                reset();
                message("Comment saved");
            } else if (state == SaveState.FAILED) {
                message("Could not save comment. Check Firestore permissions.");
            }
            if (state == SaveState.SAVED || state == SaveState.FAILED)
                draft.saveState.setValue(SaveState.IDLE);
            refresh();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        draft.start();
    }

    @Override
    public void onStop() {
        draft.stop();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        portraits.clear();
        draft.text = input.getText().toString();
        generation++;
        loading = sending = false;
        page = null;
        super.onDestroyView();
    }

    private void message(String text) {
        if (page != null)
            Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show();
    }

    private void reportMenu(View anchor, int label, Type type) {
        anchor.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(requireContext(), v);
            menu.getMenu().add(label).setOnMenuItemClickListener(item -> {
                ReportBottomSheet.open(getChildFragmentManager(),
                        new Target(draft.recipe.id, type, "", "", draft.recipe.name, null));
                return true;
            });
            menu.show();
        });
    }

    private void bindAvatar(ImageView image, RecipeComment doc) {
        byte[] photo = draft.avatars.get(doc.uid);
        image.setVisibility(photo == null ? View.GONE : View.VISIBLE);
        image.setContentDescription(doc.author);
        if (photo == null)
            return;
        Glide.with(this).load(photo).circleCrop().into(image);
        image.setOnClickListener(v -> preview(photo,
                doc.own ? null : new Target(draft.recipe.id, Type.PROFILE_PHOTO, doc.uid, "", doc.author, photo)));
    }

    private void preview(byte[] bytes, Target target) {
        PhotoPreview.show(requireActivity(), bytes, target,
                () -> ReportBottomSheet.open(getChildFragmentManager(), target));
    }

    private void render() {
        portraits.clear();
        sort.setText(draft.newest ? "Newest first" : "Oldest first");
        boolean focused = input.hasFocus();
        list.removeAllViews();
        View anchor = null;
        if (comments.isEmpty())
            page.text(list, "Be the first to comment.", 16, MUTED, false);
        Map<String, RecipeComment> byId = new HashMap<>();
        for (RecipeComment doc : comments)
            byId.put(doc.id, doc);
        List<RecipeComment> ordered = new ArrayList<>(comments);
        if (draft.newest)
            Collections.reverse(ordered);
        for (RecipeComment doc : ordered) {
            LinearLayout card = page.card(list);
            if (list.getChildCount() > 1)
                addGap(card);
            if (doc.id.equals(draft.parent))
                anchor = card;
            LinearLayout author = page.row(card);
            ImageView avatar = page.icon(author, 0, 48, 48);
            portraits.put(avatar, doc);
            bindAvatar(avatar, doc);
            page.text(author, doc.author, 17, INK, true);
            Date date = doc.created;
            if (date != null)
                page.text(card, DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM, DateFormat.SHORT).format(date), 13, MUTED, false);
            String parent = doc.parent;
            if (!"".equals(parent)) {
                RecipeComment original = byId.get(parent);
                TextView quote = page.text(card, original == null ? "Original comment deleted"
                        : "Reply to " + original.author + ": " + original.text, 14, MUTED, false);
                quote.setMaxLines(2);
                quote.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            page.text(card, doc.text, 16, INK, false);
            LinearLayout images = page.row(card);
            for (byte[] photo : doc.photos)
                thumbnail(images, photo, false, doc);
            LinearLayout actions = page.row(card);
            page.action(actions, "Reply", () -> compose(doc, false, card));
            if (!doc.own) {
                page.space(actions);
                page.action(actions, getString(R.string.report_comment),
                        () -> ReportBottomSheet.open(getChildFragmentManager(),
                                new Target(draft.recipe.id, Type.COMMENT, doc.uid, doc.id, doc.text, null)));
            } else {
                page.space(actions);
                page.action(actions, "Edit", () -> compose(doc, true, null));
                page.action(actions, "Delete", () -> new AlertDialog.Builder(requireContext())
                        .setMessage("Delete this comment and its photos?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (dialog, which) -> draft.delete(doc.id)).show());
            }
        }
        placeEditor(anchor);
        if (focused)
            input.requestFocus();
    }

    // Keep a single composer when the list is reordered or Firestore refreshes it.
    private void placeEditor(View anchor) {
        LinearLayout target = anchor == null ? page.body : list;
        int index = anchor == null ? target.indexOfChild(list) + 1 : list.indexOfChild(anchor) + 1;
        ViewGroup previous = (ViewGroup) editor.getParent();
        if (previous == target && target.indexOfChild(editor) == index)
            return;
        if (previous != null)
            previous.removeView(editor);
        if (anchor != null)
            index = list.indexOfChild(anchor) + 1;
        target.addView(editor, index);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) editor.getLayoutParams();
        params.setMarginStart(anchor == null ? 0 : page.dp(16));
        editor.setLayoutParams(params);
    }

    private void thumbnail(LinearLayout row, byte[] bytes, boolean removable, RecipeComment doc) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        if (options.outWidth <= 0 || options.outHeight <= 0 ||
                options.outWidth > 2048 || options.outHeight > 2048)
            return;
        options.inJustDecodeBounds = false;
        options.inSampleSize = Math.max(1, Math.max(options.outWidth, options.outHeight) / 200);
        ImageView image = page.icon(row, 0, 84, 84);
        image.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options));
        image.setContentDescription(removable ? "Remove photo" : "Open photo");
        image.setOnClickListener(v -> {
            if (removable) {
                if (!sending) {
                    draft.photos.remove(bytes);
                    refresh();
                }
            } else {
                preview(bytes, doc.own ? null
                        : new Target(draft.recipe.id, Type.COMMENT_PHOTO, doc.uid, doc.id, doc.author, bytes));
            }
        });
    }

    private void compose(RecipeComment doc, boolean edit, View anchor) {
        if (sending || loading)
            return;
        draft.editing = edit ? doc.id : null;
        draft.parent = edit ? "" : doc.id;
        draft.mode = edit ? "Edit comment" : "Reply to " + doc.author;
        placeEditor(anchor);
        input.setText(edit ? doc.text : "");
        draft.photos.clear();
        if (edit)
            draft.photos.addAll(doc.photos);
        refresh();
        input.requestFocus();
        input.setSelection(input.length());
        editor.post(() -> {
            if (page == null || !input.hasFocus())
                return;
            editor.requestRectangleOnScreen(new android.graphics.Rect(0, 0,
                    editor.getWidth(), editor.getHeight()), false);
            WindowCompat.getInsetsController(requireActivity().getWindow(), input)
                    .show(WindowInsetsCompat.Type.ime());
        });
    }

    private void reset() {
        input.clearFocus();
        placeEditor(null);
        draft.editing = null;
        draft.mode = draft.parent = "";
        draft.photos.clear();
        input.setText("");
        refresh();
    }

    private void refresh() {
        mode.setText(draft.mode.isEmpty() ? "Add a comment" : draft.mode);
        previews.removeAllViews();
        for (byte[] photo : draft.photos)
            thumbnail(previews, photo, true, null);
        input.setEnabled(!sending);
        cancel.setVisibility(draft.mode.isEmpty() ? View.GONE : View.VISIBLE);
        cancel.setEnabled(!sending && !loading);
        attach.setEnabled(!sending && !loading && draft.photos.size() < 3);
        attach.setText(loading ? "Loading..." : "Photo (" + draft.photos.size() + "/3)");
        submit.setEnabled(!sending && !loading);
        submit.setText(sending ? "Saving..." : draft.editing == null ? "Post" : "Save");
    }

    private void post() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            input.setError("Enter a comment");
            return;
        }
        draft.save(auth.username(), text);
    }
}

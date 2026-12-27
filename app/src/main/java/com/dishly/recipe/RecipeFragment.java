package com.dishly.recipe;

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
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.dishly.R;
import com.dishly.auth.ui.AuthViewModel;
import com.google.firebase.firestore.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.Executors;
import static com.dishly.recipe.RecipePage.*;

public final class RecipeFragment extends Fragment {
    public static final class Draft extends ViewModel {
        String editing, parent = "", mode = "", text = "";
        final List<Blob> photos = new ArrayList<>();
        boolean newest = true;
        com.google.android.gms.tasks.Task<Void> pending;
    }

    private RecipePage page;
    private RecipeRepository repo;
    private AuthViewModel auth;
    private Draft draft;
    private LinearLayout list, previews;
    private TextView mode, submit, cancel, sort, attach;
    private LinearLayout editor, stars;
    private TextView score;
    private EditText input;
    private ListenerRegistration commentsListener, ratingListener;
    private List<DocumentSnapshot> comments = Collections.emptyList();
    private boolean sending, loading;
    private int generation;

    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null || page == null) return;
        loading = true;
        refresh();
        int current = generation;
        android.content.ContentResolver resolver = requireContext().getContentResolver();
        java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            Blob result = null;
            try { result = RecipeRepository.compress(resolver, uri); }
            catch (Exception ignored) { /* Report unreadable content on the UI thread. */ }
            Blob photo = result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (current != generation) return;
                loading = false;
                if (photo == null) message("Could not load photo");
                else draft.photos.add(photo);
                refresh();
            });
        });
        executor.shutdown();
    });

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        auth = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        draft = new ViewModelProvider(this).get(Draft.class);
        repo = new RecipeRepository();
        page = new RecipePage(requireContext(), auth::openAccount);
        LinearLayout rating = page.card(page.body);
        LinearLayout title = page.row(rating);
        page.text(title,"Your rating",18,INK,true);
        page.space(title);
        score = page.text(title,"",14,ORANGE,true);
        stars = page.row(rating);
        stars.setGravity(Gravity.CENTER);
        stars.setBackground(page.box(0xfffff6e9));
        for (int i = 1; i <= 5; i++) {
            final int value = i;
            ImageView star = page.icon(stars,R.drawable.recipe_star,52,52);
            star.setLayoutParams(new LinearLayout.LayoutParams(0,page.dp(52),1));
            star.setPadding(page.dp(9),page.dp(9),page.dp(9),page.dp(9));
            star.setContentDescription(getString(R.string.recipe_rate,value));
            star.setOnClickListener(v -> repo.rate(value)
                    .addOnFailureListener(e -> message("Could not save rating")));
        }
        showRating(0);
        LinearLayout heading = page.row(page.body);
        page.text(heading,"Discussion",24,INK,true);
        page.space(heading);
        sort = page.action(heading,"",() -> {
            draft.newest = !draft.newest;
            render();
        });
        list = page.column(page.body);
        editor = page.card(page.body);
        addGap(editor);
        mode = page.text(editor,"",16,INK,true);
        input = new EditText(requireContext());
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setHint("Write a comment...");
        input.setMinLines(2);
        input.setMaxLines(6);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        input.setText(draft.text);
        editor.addView(input,-1,-2);
        previews = page.row(editor);
        LinearLayout buttons = page.row(editor);
        attach = page.action(buttons,"Add photo",() -> picker.launch("image/*"));
        cancel = page.action(buttons,"Cancel",this::reset);
        page.space(buttons);
        submit = page.action(buttons,"Post",this::post);
        submit.setPadding(page.dp(16),0,page.dp(16),0);
        submit.setBackground(page.box(ORANGE));
        submit.setTextColor(0xffffffff);
        if (draft.pending != null) observeSave();
        else refresh();
        render();
        return page.scroll;
    }

    private void showRating(int value) {
        score.setText(value == 0 ? getString(R.string.recipe_rate_hint)
                : getString(R.string.recipe_score,value));
        for (int i = 0; i < stars.getChildCount(); i++) {
            ImageView star = (ImageView) stars.getChildAt(i);
            star.setSelected(i + 1 == value);
            star.setColorFilter(i < value ? 0xffed9000 : 0xffd8cabe);
        }
    }

    private void addGap(View view) {
        ((LinearLayout.LayoutParams)view.getLayoutParams()).topMargin = page.dp(8);
    }

    @Override public void onStart() {
        super.onStart();
        ratingListener = repo.ratings.addSnapshotListener((snapshot,error) -> {
            if (snapshot == null) {
                page.average.setText(com.dishly.R.string.recipe_unavailable);
                return;
            }
            RatingSummary summary = new RatingSummary();
            for (DocumentSnapshot doc : snapshot) {
                summary.add(doc.getLong("stars").intValue(), doc.getId().equals(repo.uid));
            }
            showRating(summary.personalRating());
            page.average.setText(summary.display(Locale.getDefault()));
        });
        commentsListener = repo.comments.orderBy("created").addSnapshotListener((snapshot,error) -> {
            if (snapshot == null) {
                placeEditor(null);
                list.removeAllViews();
                page.text(list,"Comments unavailable. Check Firestore permissions.",15,MUTED,false);
                return;
            }
            comments = snapshot.getDocuments();
            render();
        });
    }

    @Override public void onStop() {
        commentsListener.remove();
        ratingListener.remove();
        super.onStop();
    }

    @Override public void onDestroyView() {
        draft.text = input.getText().toString();
        generation++;
        loading = sending = false;
        page = null;
        super.onDestroyView();
    }

    private void message(String text) {
        if (page != null) Toast.makeText(requireContext(),text,Toast.LENGTH_LONG).show();
    }

    private void render() {
        sort.setText(draft.newest ? "Newest first" : "Oldest first");
        boolean focused = input.hasFocus();
        list.removeAllViews();
        View anchor = null;
        if (comments.isEmpty()) page.text(list,"Be the first to comment.",16,MUTED,false);
        Map<String,DocumentSnapshot> byId = new HashMap<>();
        for (DocumentSnapshot doc : comments) byId.put(doc.getId(),doc);
        List<DocumentSnapshot> ordered = new ArrayList<>(comments);
        if (draft.newest) Collections.reverse(ordered);
        for (DocumentSnapshot doc : ordered) {
            LinearLayout card = page.card(list);
            if (list.getChildCount() > 1) addGap(card);
            if (doc.getId().equals(draft.parent)) anchor = card;
            page.text(card,doc.getString("author"),17,INK,true);
            Date date = doc.getDate("created", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            if (date != null) page.text(card,DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM,DateFormat.SHORT).format(date),13,MUTED,false);
            String parent = doc.getString("parent");
            if (!"".equals(parent)) {
                DocumentSnapshot original = byId.get(parent);
                TextView quote = page.text(card,original == null ? "Original comment deleted" :
                        "Reply to " + original.getString("author") + ": " + original.getString("text"),14,MUTED,false);
                quote.setMaxLines(2);
                quote.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            page.text(card,doc.getString("text"),16,INK,false);
            LinearLayout images = page.row(card);
            for (Blob photo : photos(doc)) thumbnail(images,photo,false);
            LinearLayout actions = page.row(card);
            page.action(actions,"Reply",() -> compose(doc,false,card));
            if (repo.uid.equals(doc.getString("uid"))) {
                page.space(actions);
                page.action(actions,"Edit",() -> compose(doc,true,null));
                page.action(actions,"Delete",() -> new AlertDialog.Builder(requireContext())
                        .setMessage("Delete this comment and its photos?")
                        .setNegativeButton("Cancel",null)
                        .setPositiveButton("Delete",(dialog,which) -> doc.getReference().delete()
                                .addOnFailureListener(e -> message("Could not delete comment"))
                                .addOnSuccessListener(v -> {
                                    if (page != null && doc.getId().equals(draft.editing)) reset();
                                })).show());
            }
        }
        placeEditor(anchor);
        if (focused) input.requestFocus();
    }

    // Keep a single composer when the list is reordered or Firestore refreshes it.
    private void placeEditor(View anchor) {
        LinearLayout target = anchor == null ? page.body : list;
        int index = anchor == null ? target.indexOfChild(list) + 1 : list.indexOfChild(anchor) + 1;
        ViewGroup previous = (ViewGroup) editor.getParent();
        if (previous == target && target.indexOfChild(editor) == index) return;
        if (previous != null) previous.removeView(editor);
        if (anchor != null) index = list.indexOfChild(anchor) + 1;
        target.addView(editor,index);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) editor.getLayoutParams();
        params.setMarginStart(anchor == null ? 0 : page.dp(16));
        editor.setLayoutParams(params);
    }

    @SuppressWarnings("unchecked")
    private List<Blob> photos(DocumentSnapshot doc) {
        return (List<Blob>)doc.get("photos");
    }

    private void thumbnail(LinearLayout row, Blob photo, boolean removable) {
        byte[] bytes = photo.toBytes();
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if (options.outWidth <= 0 || options.outHeight <= 0 ||
                options.outWidth > 2048 || options.outHeight > 2048) return;
        options.inJustDecodeBounds = false;
        options.inSampleSize = Math.max(1, Math.max(options.outWidth,options.outHeight)/200);
        ImageView image = page.icon(row,0,84,84);
        image.setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.length,options));
        image.setContentDescription(removable ? "Remove photo" : "Open photo");
        image.setOnClickListener(v -> {
            if (removable) {
                if (!sending) {
                    draft.photos.remove(photo);
                    refresh();
                }
            } else {
                ImageView full = new ImageView(requireContext());
                full.setAdjustViewBounds(true);
                full.setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,bytes.length));
                new AlertDialog.Builder(requireContext()).setView(full).setPositiveButton("Close",null).show();
            }
        });
    }

    private void compose(DocumentSnapshot doc, boolean edit, View anchor) {
        if (sending || loading) return;
        draft.editing = edit ? doc.getId() : null;
        draft.parent = edit ? "" : doc.getId();
        draft.mode = edit ? "Edit comment" : "Reply to " + doc.getString("author");
        placeEditor(anchor);
        input.setText(edit ? doc.getString("text") : "");
        draft.photos.clear();
        if (edit) draft.photos.addAll(photos(doc));
        refresh();
        input.requestFocus();
        input.setSelection(input.length());
        editor.post(() -> {
            if (page == null || !input.hasFocus()) return;
            editor.requestRectangleOnScreen(new android.graphics.Rect(0,0,
                    editor.getWidth(),editor.getHeight()),false);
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
        for (Blob photo : draft.photos) thumbnail(previews,photo,true);
        input.setEnabled(!sending);
        cancel.setVisibility(draft.mode.isEmpty() ? View.GONE : View.VISIBLE);
        cancel.setEnabled(!sending && !loading);
        attach.setEnabled(!sending && !loading && draft.photos.size()<3);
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
        draft.pending = repo.save(draft.editing,draft.parent,auth.username(),text,draft.photos);
        observeSave();
    }

    private void observeSave() {
        sending = true;
        refresh();
        int current = generation;
        draft.pending.addOnCompleteListener(task -> {
            if (current != generation) return;
            draft.pending = null;
            sending = false;
            if (task.isSuccessful()) {
                reset();
                message("Comment saved");
            } else {
                refresh();
                message("Could not save comment. Check Firestore permissions.");
            }
        });
    }
}

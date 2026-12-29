package com.dishly.data.local;

import android.content.res.Resources;
import android.content.res.XmlResourceParser;

import com.dishly.R;
import com.dishly.domain.model.HomeRecipe;

import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class WebRecipes {
    private WebRecipes() {}

    public static List<HomeRecipe> read(Resources resources) {
        List<HomeRecipe> result = new ArrayList<>();
        try (XmlResourceParser xml = resources.getXml(R.xml.home_recipes)) {
            HomeRecipe recipe = null;
            while (xml.next() != XmlResourceParser.END_DOCUMENT) {
                if (xml.getEventType() != XmlResourceParser.START_TAG)
                    continue;
                switch (xml.getName()) {
                    case "recipe":
                        recipe = new HomeRecipe(xml.getAttributeValue(null, "id"),
                                xml.getAttributeValue(null, "name"),
                                xml.getAttributeIntValue(null, "minutes", 0),
                                Long.parseLong(xml.getAttributeValue(null, "publishedAt")),
                                xml.getAttributeResourceValue(null, "photo", 0));
                        recipe.author = xml.getAttributeValue(null, "author");
                        recipe.story = xml.getAttributeValue(null, "story");
                        recipe.servings = xml.getAttributeIntValue(null, "servings", 0);
                        recipe.meal = label(resources, xml, "meal");
                        recipe.dish = label(resources, xml, "dish");
                        recipe.diet = label(resources, xml, "diet");
                        result.add(recipe);
                        break;
                    case "ingredient":
                        String id = xml.getAttributeValue(null, "id");
                        recipe.ingredients.put(id, xml.getAttributeValue(null, "name"));
                        recipe.amounts.put(id, xml.getAttributeValue(null, "amount"));
                        break;
                    case "step":
                        String method = label(resources, xml, "method");
                        if (!recipe.preparations.contains(method)) recipe.preparations.add(method);
                        recipe.steps.put(xml.getAttributeValue(null, "title"), xml.getAttributeValue(null, "body"));
                        break;
                    case "allergen":
                        recipe.allergens.add(label(resources, xml, "name"));
                        break;
                }
            }
        } catch (IOException | XmlPullParserException error) {
            throw new IllegalStateException(error);
        }
        return result;
    }

    private static String label(Resources resources, XmlResourceParser xml, String key) {
        return resources.getString(xml.getAttributeResourceValue(null, key, 0));
    }
}

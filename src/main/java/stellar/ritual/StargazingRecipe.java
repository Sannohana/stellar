package stellar.ritual;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/**
 * Data-driven ritual recipe performed on the single-block Astrolabe Altar under a clear night sky.
 * Supports counted ingredients in any order so players can insert items freely.
 */
public final class StargazingRecipe implements Recipe<Container> {
    public record Entry(Ingredient ingredient, int count) {}

    private final ResourceLocation id;
    private final List<Entry> entries;
    private final ItemStack result;
    private final int baseTicks;

    public StargazingRecipe(ResourceLocation id, List<Entry> entries, ItemStack result, int baseTicks) {
        this.id = id;
        this.entries = List.copyOf(entries);
        this.result = result.copy();
        this.baseTicks = Math.max(20, baseTicks);
    }

    public List<Entry> entries() { return entries; }
    public ItemStack resultCopy() { return result.copy(); }
    public int baseTicks() { return baseTicks; }

    public int totalIngredientCount() {
        int sum = 0;
        for (var e : entries) sum += e.count();
        return sum;
    }

    /** Matches when the altar holds the exact multiset of required items (order-independent). */
    public boolean matchesItems(List<ItemStack> stored) {
        int nonEmpty = 0;
        for (var stack : stored) if (!stack.isEmpty()) nonEmpty += stack.getCount();
        if (nonEmpty != totalIngredientCount()) return false;

        // Track remaining unit count per stored slot.
        int[] avail = new int[stored.size()];
        for (int i = 0; i < stored.size(); i++) avail[i] = stored.get(i).isEmpty() ? 0 : stored.get(i).getCount();

        for (var entry : entries) {
            int needed = entry.count();
            for (int i = 0; i < stored.size() && needed > 0; i++) {
                if (avail[i] > 0 && entry.ingredient().test(stored.get(i))) {
                    int take = Math.min(avail[i], needed);
                    avail[i] -= take;
                    needed -= take;
                }
            }
            if (needed > 0) return false;
        }
        return true;
    }

    @Override
    public boolean matches(Container container, Level level) {
        List<ItemStack> items = new ArrayList<>(container.getContainerSize());
        for (int i = 0; i < container.getContainerSize(); i++) items.add(container.getItem(i));
        return matchesItems(items);
    }

    @Override public ItemStack assemble(Container container, RegistryAccess access) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(RegistryAccess access) { return result.copy(); }
    @Override public ResourceLocation getId() { return id; }
    @Override public RecipeSerializer<?> getSerializer() { return RitualRegistry.STARGAZING_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return RitualRegistry.STARGAZING_TYPE.get(); }
    @Override public boolean isSpecial() { return true; }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (var entry : entries) {
            for (int i = 0; i < entry.count(); i++) list.add(entry.ingredient());
        }
        return list;
    }

    public static final class Serializer implements RecipeSerializer<StargazingRecipe> {
        @Override
        public StargazingRecipe fromJson(ResourceLocation id, JsonObject json) {
            JsonArray arr = GsonHelper.getAsJsonArray(json, "ingredients");
            List<Entry> entries = new ArrayList<>();
            for (var el : arr) {
                JsonObject obj = el.getAsJsonObject();
                int count = GsonHelper.getAsInt(obj, "count", 1);
                Ingredient ing = obj.has("ingredient")
                        ? Ingredient.fromJson(obj.get("ingredient"))
                        : Ingredient.fromJson(obj);
                entries.add(new Entry(ing, Math.max(1, count)));
            }
            ItemStack result = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));
            int ticks = GsonHelper.getAsInt(json, "ticks", 240);
            return new StargazingRecipe(id, entries, result, ticks);
        }

        @Override
        public StargazingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            List<Entry> entries = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                Ingredient ing = Ingredient.fromNetwork(buf);
                int count = buf.readVarInt();
                entries.add(new Entry(ing, count));
            }
            ItemStack result = buf.readItem();
            int ticks = buf.readVarInt();
            return new StargazingRecipe(id, entries, result, ticks);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, StargazingRecipe recipe) {
            buf.writeVarInt(recipe.entries.size());
            for (var entry : recipe.entries) {
                entry.ingredient().toNetwork(buf);
                buf.writeVarInt(entry.count());
            }
            buf.writeItem(recipe.result);
            buf.writeVarInt(recipe.baseTicks);
        }
    }
}

package sircow.reverbcompass.recipe;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NonNull;
import sircow.reverbcompass.component.ModComponents;

import java.util.List;
import java.util.Optional;

public final class ReverbCompassRecipe extends NormalCraftingRecipe {
    public static final MapCodec<ReverbCompassRecipe> MAP_CODEC = RecordCodecBuilder.<ReverbCompassRecipe>mapCodec(instance -> instance.group(
        Recipe.CommonInfo.MAP_CODEC.forGetter((ReverbCompassRecipe recipe) -> recipe.commonInfo),
        CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter((ReverbCompassRecipe recipe) -> recipe.bookInfo),
        Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter((ReverbCompassRecipe recipe) -> recipe.ingredients)
    ).apply(instance, ReverbCompassRecipe::new)).validate(ReverbCompassRecipe::requireLodestoneCompass);

    public static final StreamCodec<RegistryFriendlyByteBuf, ReverbCompassRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC, (ReverbCompassRecipe recipe) -> recipe.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC, (ReverbCompassRecipe recipe) -> recipe.bookInfo,
        Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), (ReverbCompassRecipe recipe) -> recipe.ingredients,
        ReverbCompassRecipe::new
    );

    private final List<Ingredient> ingredients;

    public ReverbCompassRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, List<Ingredient> ingredients) {
        super(commonInfo, bookInfo);
        this.ingredients = ingredients;
    }

    public static boolean isLodestoneCompassInput(ItemStack stack) {
        return stack.getItem() instanceof CompassItem && stack.has(DataComponents.LODESTONE_TRACKER) && !stack.has(ModComponents.REVERB_COMPASS);
    }

    public static boolean acceptsInput(Ingredient ingredient, ItemStack stack) {
        if (!ingredient.test(stack)) return false;
        return !(stack.getItem() instanceof CompassItem) || isLodestoneCompassInput(stack);
    }

    private static boolean acceptsLodestoneCompass(Ingredient ingredient) {
        return BuiltInRegistries.ITEM.stream()
            .filter(item -> item instanceof CompassItem)
            .map(BuiltInRegistries.ITEM::wrapAsHolder)
            .anyMatch(ingredient::acceptsItem);
    }

    private static DataResult<ReverbCompassRecipe> requireLodestoneCompass(ReverbCompassRecipe recipe) {
        if (recipe.ingredients.stream().anyMatch(ReverbCompassRecipe::acceptsLodestoneCompass)) return DataResult.success(recipe);
        return DataResult.error(() -> "Reverb compass recipe must have \"minecraft:compass\" as an ingredient");
    }

    @Override
    public boolean matches(CraftingInput input, @NonNull Level level) {
        if (input.ingredientCount() != this.ingredients.size()) return false;
        if (!input.stackedContents().canCraft(this, null)) return false;

        return input.items().stream().anyMatch(ReverbCompassRecipe::isLodestoneCompassInput);
    }

    @Override
    public @NonNull ItemStack assemble(CraftingInput craftingInput) {
        for (ItemStack stack : craftingInput.items()) {
            if (!isLodestoneCompassInput(stack)) continue;

            ItemStack result = stack.copy();
            result.setCount(1);
            result.set(ModComponents.REVERB_COMPASS, true);

            return result;
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected @NonNull PlacementInfo createPlacementInfo() {
        return PlacementInfo.create(this.ingredients);
    }

    @Override
    public @NonNull List<RecipeDisplay> display() {
        ItemStack result = new ItemStack(Items.COMPASS);
        result.set(ModComponents.REVERB_COMPASS, true);

        return List.of(
            new ShapelessCraftingRecipeDisplay(
                this.ingredients.stream().map(ReverbCompassRecipe::ingredientDisplay).toList(),
                new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromStack(result)),
                new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)
            )
        );
    }

    private static SlotDisplay ingredientDisplay(Ingredient ingredient) {
        if (acceptsLodestoneCompass(ingredient)) {
            ItemStack lodestoneCompass = new ItemStack(Items.COMPASS);
            lodestoneCompass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.empty(), true));

            return new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromStack(lodestoneCompass));
        }
        return ingredient.display();
    }

    @Override
    public @NonNull RecipeSerializer<? extends NormalCraftingRecipe> getSerializer() {
        return ModRecipes.REVERB_COMPASS_SERIALIZER;
    }
}

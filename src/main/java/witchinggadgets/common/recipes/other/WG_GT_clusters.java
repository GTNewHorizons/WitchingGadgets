package witchinggadgets.common.recipes.other;

import static gregtech.api.recipe.RecipeMaps.centrifugeRecipes;
import static gregtech.api.recipe.RecipeMaps.fluidExtractionRecipes;
import static gregtech.api.recipe.RecipeMaps.maceratorRecipes;
import static gregtech.api.recipe.RecipeMaps.sifterRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static witchinggadgets.common.recipes.WG_other_recipes.addBlastTripling;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.ruling_0.materiallib.api.Material;
import com.ruling_0.materiallib.api.MaterialLibAPI;
import com.ruling_0.materiallib.api.Shape;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.materials.FluidShapes;
import gregtech.api.enums.materials.Materials;
import gregtech.api.enums.materials.Shapes;
import gregtech.api.material.GTMaterialFlag;
import gregtech.api.material.MaterialUtils;
import gregtech.api.recipe.RecipeMaps;
import witchinggadgets.common.WGContent;
import witchinggadgets.common.recipes.alchemic.WG_alchemic_clusters;
import witchinggadgets.common.recipes.alchemic.WG_alchemic_clusters.ClusterInfo;
import witchinggadgets.common.util.Utilities;

public class WG_GT_clusters {

    public static void registerClusterRecipesGT() {
        for (ClusterInfo clusterInfo : WG_alchemic_clusters.CLUSTER_INFO.values()) {
            ItemStack cluster = new ItemStack(WGContent.ItemCluster, 1, clusterInfo.meta().getMeta());

            Material material = clusterInfo.getGT5uMaterial();
            if (!clusterInfo.ebf()) {
                addBlastTripling(clusterInfo.matName());
            }

            int oreMultiplier = material == null ? 1 : MaterialUtils.oreMultiplier(material);

            if (material == Materials.Oilsands) {
                GTValues.RA.stdBuilder().itemInputs(Utilities.copyStackWithSize(cluster, 1))
                        .fluidOutputs(
                                MaterialLibAPI.findFluidStack(Materials.OilHeavy, FluidShapes.fluidGt, (int) 4000L))
                        .eut(TierEU.RECIPE_MV).duration(60 * SECONDS).addTo(centrifugeRecipes);
            } else if (MaterialUtils.hasFlag(material, GTMaterialFlag.ICE_ORE)) {
                GTValues.RA.stdBuilder().itemInputs(cluster.copy()).fluidOutputs(
                        MaterialLibAPI.findFluidStack(material, FluidShapes.fluidGt, (int) (1000L * oreMultiplier)))
                        .duration(5 * SECONDS).eut(TierEU.RECIPE_MV).addTo(RecipeMaps.fluidExtractionRecipes);
            } else {
                ItemStack dusts = clusterInfo.getPart(Shapes.dust, 1);
                ItemStack tinyDusts = clusterInfo.getPart(Shapes.dustTiny, 1);

                if ("NaquadahEnriched".equals(clusterInfo.matName())) {
                    dusts = MaterialLibAPI.getStack(Materials.EnrichedNaquadahOxideMixture, Shapes.dust, 1);
                    tinyDusts = MaterialLibAPI.getStack(Materials.EnrichedNaquadahOxideMixture, Shapes.dustTiny, 1);
                }
                ItemStack gems = clusterInfo.getPart(Shapes.gem, 1);

                if (dusts != null && tinyDusts != null) {
                    int tinyDustCount = oreMultiplier * 22;

                    int dustCount = tinyDustCount / 9;
                    tinyDustCount -= dustCount * 9;

                    GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                            .itemOutputs(
                                    Utilities.copyStackWithSize(dusts, dustCount),
                                    Utilities.copyStackWithSize(tinyDusts, tinyDustCount))
                            .eut(TierEU.RECIPE_LV).duration(30 * SECONDS).addTo(maceratorRecipes);
                }

                if (!clusterInfo.ebf() && clusterInfo.liquid() != null) {
                    int moltenAmount = oreMultiplier * 22 * (144 / 9);

                    GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                            .fluidOutputs(Utilities.copyStackWithAmount(clusterInfo.liquid(), moltenAmount))
                            .eut(TierEU.RECIPE_MV).duration(60 * SECONDS).addTo(fluidExtractionRecipes);
                }

                if (gems != null) {
                    switch (clusterInfo.matName()) {
                        case "Tanzanite", "Sapphire", "Olivine", "GreenSapphire", "Opal", "Amethyst", "Emerald", "Ruby", "Diamond", "FoolsRuby", "BlueTopaz", "GarnetRed", "Topaz", "Jasper", "GarnetYellow" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 1),
                                            gemTier(material, Shapes.gemFlawless, gems, 1),
                                            gems,
                                            gemTier(material, Shapes.gemFlawed, gems, 1),
                                            gemTier(material, Shapes.gemChipped, gems, 1),
                                            gemTier(material, Shapes.dust, gems, 1))
                                    .outputChances(600, 2400, 9000, 2800, 5600, 7000).duration(80 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        case "CertusQuartz", "NetherQuartz" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 2),
                                            gemTier(material, Shapes.gemFlawless, gems, 2),
                                            gemTier(material, Shapes.gem, gems, 2),
                                            gemTier(material, Shapes.gemFlawed, gems, 2),
                                            gemTier(material, Shapes.gemChipped, gems, 2),
                                            gemTier(material, Shapes.dust, gems, 2))
                                    .outputChances(200, 800, 3000, 4000, 8000, 10000).duration(160 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        case "Apatite" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 4),
                                            gemTier(material, Shapes.gemFlawless, gems, 4),
                                            gemTier(material, Shapes.gem, gems, 4),
                                            gemTier(material, Shapes.gemFlawed, gems, 4),
                                            gemTier(material, Shapes.gemChipped, gems, 4),
                                            gemTier(material, Shapes.dust, gems, 4))
                                    .outputChances(200, 800, 3000, 4000, 8000, 10000).duration(32 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        case "Amber" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 2),
                                            gemTier(material, Shapes.gemFlawless, gems, 2),
                                            gemTier(material, Shapes.gem, gems, 2),
                                            gemTier(material, Shapes.gemFlawed, gems, 2),
                                            gemTier(material, Shapes.gemChipped, gems, 2),
                                            gemTier(material, Shapes.dust, gems, 2))
                                    .outputChances(600, 2400, 9000, 2800, 5600, 7000).duration(160 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        case "Lapis", "Sodalite", "Lazurite" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 6),
                                            gemTier(material, Shapes.gemFlawless, gems, 6),
                                            gemTier(material, Shapes.gem, gems, 6),
                                            gemTier(material, Shapes.gemFlawed, gems, 6),
                                            gemTier(material, Shapes.gemChipped, gems, 6),
                                            gemTier(material, Shapes.dust, gems, 6))
                                    .outputChances(200, 800, 3000, 4000, 8000, 10000).duration(480 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        case "Monazite" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 8),
                                            gemTier(material, Shapes.gemFlawless, gems, 8),
                                            gemTier(material, Shapes.gem, gems, 6),
                                            gemTier(material, Shapes.gemFlawed, gems, 8),
                                            gemTier(material, Shapes.gemChipped, gems, 8),
                                            gemTier(material, Shapes.dust, gems, 8))
                                    .outputChances(200, 800, 3000, 4000, 8000, 10000).duration(640 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        case "Coal" -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            new ItemStack(Items.coal, 2, 0),
                                            new ItemStack(Items.coal, 2, 0),
                                            new ItemStack(Items.coal, 2, 0),
                                            new ItemStack(Items.coal, 2, 0),
                                            new ItemStack(Items.coal, 2, 0),
                                            MaterialLibAPI.getStack(Materials.Coal, Shapes.dust, 2))
                                    .outputChances(10000, 9000, 8000, 7000, 6000, 5000).duration(60 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                        default -> {
                            GTValues.RA.stdBuilder().itemInputs(cluster.copy())
                                    .itemOutputs(
                                            gemTier(material, Shapes.gemExquisite, gems, 1),
                                            gemTier(material, Shapes.gemFlawless, gems, 1),
                                            gems,
                                            gemTier(material, Shapes.gemFlawed, gems, 1),
                                            gemTier(material, Shapes.gemChipped, gems, 1),
                                            gemTier(material, Shapes.dust, gems, 1))
                                    .outputChances(200, 800, 3000, 4000, 8000, 10000).duration(80 * SECONDS)
                                    .eut(TierEU.RECIPE_LV).addTo(sifterRecipes);
                        }
                    }
                }
            }
        }
    }

    private static ItemStack gemTier(Material material, Shape shape, ItemStack gems, int amount) {
        if (material.hasShape(shape)) return MaterialLibAPI.getStack(material, shape, amount);
        return Utilities.copyStackWithSize(gems, amount);
    }
}

package gregtech.material;

import com.google.gson.annotations.SerializedName;

/** Ways to process a material that can turn it into a different one, such as smelting an ore mineral into its metal. */
public enum ProcessingStep {
    @SerializedName("crushing") CRUSHING,
    @SerializedName("pulver") PULVERIZING,
    @SerializedName("smelting") SMELTING,
    @SerializedName("solidifying") SOLIDIFYING,
    @SerializedName("smashing") SMASHING,
    @SerializedName("cutting") CUTTING,
    @SerializedName("working") WORKING,
    @SerializedName("forging") FORGING,
    @SerializedName("burning") BURNING,
    @SerializedName("bending") BENDING,
    @SerializedName("compressing") COMPRESSING,
    @SerializedName("generifying") GENERIFYING
}

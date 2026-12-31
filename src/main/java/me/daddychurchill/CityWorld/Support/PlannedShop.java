package me.daddychurchill.CityWorld.Support;

/** A lot whose ground floor may have been laid out as a shop by {@link ShopPlan} (8.2): what {@link ShopFitter} asks. */
public interface PlannedShop {

	/** The shop's floor as it was planned; null where it was not. */
	ShopPlan shopFloor();

	/** The height of that floor. */
	int shopFloorAt();
}

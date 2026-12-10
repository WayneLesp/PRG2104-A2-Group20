package a2.model

/** Represents one validated record from the NYC Restaurants dataset.
  *
  * @param orderId             unique order identifier (raw text; ignored by analyses)
  * @param customerId          customer identifier (raw text; ignored by analyses)
  * @param restaurantName      restaurant name (required non-empty text)
  * @param cuisineType         cuisine category (required non-empty text)
  * @param costOfTheOrder      order cost in USD (required finite number)
  * @param dayOfTheWeek        day category such as Weekday or Weekend (required non-empty text)
  * @param rating              customer rating or "Not given" (raw text; ignored by analyses)
  * @param foodPreparationTime preparation time in minutes (required finite number)
  * @param deliveryTime        delivery time in minutes (required finite number)
  */
// ai-assisted: #1 (B)
final case class OrderRow(
  orderId: String,
  customerId: String,
  restaurantName: String,
  cuisineType: String,
  costOfTheOrder: Double,
  dayOfTheWeek: String,
  rating: String,
  foodPreparationTime: Double,
  deliveryTime: Double
)

/** Column header constants and submission.json column groups for dataset #4. */
object OrderRow:
  val OrderId: String             = "order_id"
  val CustomerId: String          = "customer_id"
  val RestaurantName: String      = "restaurant_name"
  val CuisineType: String         = "cuisine_type"
  val CostOfTheOrder: String      = "cost_of_the_order"
  val DayOfTheWeek: String        = "day_of_the_week"
  val Rating: String              = "rating"
  val FoodPreparationTime: String = "food_preparation_time"
  val DeliveryTime: String        = "delivery_time"

  /** Columns listed in submission.json that must parse as finite Doubles. */
  val NumericColumns: Set[String] = Set(
    CostOfTheOrder,
    FoodPreparationTime,
    DeliveryTime
  )

  /** All columns named in submission.json (non-empty after trimming). */
  val RequiredColumns: Set[String] = Set(
    RestaurantName,
    CuisineType,
    CostOfTheOrder,
    DayOfTheWeek,
    FoodPreparationTime,
    DeliveryTime
  )

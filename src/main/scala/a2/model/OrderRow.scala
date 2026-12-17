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
  * @param foodPreparationTime preparation time in minutes (raw text; ignored by analyses)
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
  foodPreparationTime: String,
  deliveryTime: Double
)

/** Column header constants and submission.json column groups for dataset #4. */
object OrderRow:
  /** Header name for the order identifier column. */
  val OrderId: String             = "order_id"
  /** Header name for the customer identifier column. */
  val CustomerId: String          = "customer_id"
  /** Header name for the restaurant name column (Q1/Q3 key). */
  val RestaurantName: String      = "restaurant_name"
  /** Header name for the cuisine category column (Q2 key). */
  val CuisineType: String         = "cuisine_type"
  /** Header name for the order cost column (Q1–Q4 numeric metric). */
  val CostOfTheOrder: String      = "cost_of_the_order"
  /** Header name for the day-of-week period column (Q4 key). */
  val DayOfTheWeek: String        = "day_of_the_week"
  /** Header name for the customer rating column. */
  val Rating: String              = "rating"
  /** Header name for the food preparation time column. */
  val FoodPreparationTime: String = "food_preparation_time"
  /** Header name for the delivery time column (Q3 numeric metric). */
  val DeliveryTime: String        = "delivery_time"

  /** All columns named in submission.json (non-empty after trimming). */
  val RequiredColumns: Set[String] = Set(
    RestaurantName,
    CuisineType,
    CostOfTheOrder,
    DayOfTheWeek,
    DeliveryTime
  )

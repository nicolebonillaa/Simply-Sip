# Simply Sip — Ratings and Reviews API

## Overview

Implemented ratings and reviews for drinks and cafés using the existing Spring Boot backend, MySQL database, and JWT authentication.

## Requirements

- Authenticated users can create, edit, and delete their own reviews.
- Ratings must be whole numbers between 1 and 5.
- Written feedback is optional.
- Each user can submit one review per drink or café.
- Review authors are identified through JWT authentication.
- Public usernames are displayed instead of private account information.
- Reviews include creation and update timestamps.

## Database Design

The Review entity contains:

- id
- user
- drink
- location
- rating
- feedback
- createdAt
- updatedAt

Each review must reference exactly one drink or café. Café reviews reference the existing Location entity.

Database constraints prevent duplicate reviews and enforce valid ratings and review targets.

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/reviews | Create a review |
| GET | /api/reviews/drinks/{drinkId} | Retrieve drink reviews |
| GET | /api/reviews/cafes/{locationId} | Retrieve café reviews |
| PUT | /api/reviews/{reviewId} | Update an owned review |
| DELETE | /api/reviews/{reviewId} | Delete an owned review |
| GET | /api/reviews/drinks/{drinkId}/summary | Retrieve drink rating summary |
| GET | /api/reviews/cafes/{locationId}/summary | Retrieve café rating summary |

## Rating Summaries

- Calculate the average rating using stored reviews.
- Return the total number of reviews.
- Return a null average and zero count for items without reviews.
- Reflect changes after creation, editing, and deletion.
- Support future admin moderation integration.

Example response:

```json
{
    "averageRating": 4.5,
    "reviewCount": 2
}
```

Example response for an item without reviews:

```json
{
    "averageRating": null,
    "reviewCount": 0
}
```

## Security and Validation

- 400: Invalid rating or request
- 403: Unauthenticated request or unauthorized modification
- 404: Review or target not found
- 409: Duplicate review

Creating, editing, and deleting reviews requires a valid JWT token.
Users can only modify their own reviews.

## Request and Response Examples

### Create a Drink Review

POST /api/reviews

```json
{
    "drinkId": 2,
    "rating": 5,
    "feedback": "Really enjoyed this drink!"
}
```

### Create a Café Review

POST /api/reviews

```json
{
    "locationId": 1,
    "rating": 4,
    "feedback": "Great café and friendly service!"
}
```

### Update a Review

PUT /api/reviews/{reviewId}

```json
{
    "rating": 3,
    "feedback": "Updated my review."
}
```

### Example Review Response

```json
{
    "id": 1,
    "drinkId": 2,
    "locationId": null,
    "username": "Anonymous",
    "rating": 5,
    "feedback": "Really enjoyed this drink!",
    "createdAt": "2026-12-03T17:00:00",
    "updatedAt": "2026-12-03T17:00:00"
}
```

## Testing

Added 15 automated tests for review functionality.

All 86 project tests passed with zero failures or errors.

Manual API testing using PowerShell and MySQL verified:

- Drink and café review creation
- Review editing and deletion
- Duplicate review prevention
- Invalid and decimal rating rejection
- Dynamic rating summaries
- Authentication enforcement
- Cross-user ownership protection

## Integration

Coordinate request and response fields with the frontend team and authentication requirements with the backend lead.

The frontend does not need to provide a user ID when creating reviews.

Rating summaries are included in drink and café list and detail responses.

Reviews will not influence the initial recommendation algorithm.

Endpoint names and response formats are subject to team confirmation.

## Future Improvements

- Integrate admin review moderation.
- Verify rating summaries following admin moderation.
- Verify database behavior when parent records are deleted.
- Verify rating summaries in additional API responses.
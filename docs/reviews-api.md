# Simply Sip — Ratings and Reviews API

## Overview

Implement ratings and reviews for drinks and cafés using the existing Spring Boot backend, MySQL database, and JWT authentication.

## Requirements

- Authenticated users can create, edit, and delete their own reviews.
- Ratings must be whole numbers between 1 and 5.
- Written feedback is optional.
- Each user can submit one review per drink or café.
- Review authors are identified through JWT authentication.
- Public usernames are displayed instead of private account information.
- Reviews include creation and update timestamps.

## Database Design

The Review entity will contain:

- id
- user
- drink
- location
- rating
- feedback
- createdAt
- updatedAt

Each review must reference exactly one drink or café. Café reviews reference the existing Location entity.

Database constraints will prevent duplicate reviews.

## Proposed API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/reviews | Create a review |
| GET | /api/reviews/drinks/{drinkId} | Retrieve drink reviews and rating summary |
| GET | /api/reviews/cafes/{locationId} | Retrieve café reviews and rating summary |
| PUT | /api/reviews/{reviewId} | Update an owned review |
| DELETE | /api/reviews/{reviewId} | Delete an owned review |

## Rating Summaries

- Calculate the average rating using stored reviews.
- Return the total number of reviews.
- Return a null average and zero count for items without reviews.
- Reflect changes after creation, editing, deletion, and future admin moderation.

## Security and Validation

- 400: Invalid rating or request
- 401: Unauthenticated request
- 403: Unauthorized modification
- 404: Review or target not found
- 409: Duplicate review

## Integration

Coordinate request and response fields with the frontend team and authentication requirements with the backend lead.

Reviews will not influence the initial recommendation algorithm.

Endpoint names and response formats are subject to team confirmation.

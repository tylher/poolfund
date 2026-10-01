CREATE TABLE circles(
    circle_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(120) NOT NULL ,
    target_amount NUMERIC(14,2) NOT NULL ,
    contribution_amount NUMERIC(14,2) NOT NULL,
    frequency VARCHAR(20) NOT NULL ,
    cycle_type VARCHAR(20) NOT NULL ,
    owner_user_id UUID NOT NULL ,
    start_date TIMESTAMP NOT NULL ,
    end_date TIMESTAMP,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT now()
)

CREATE TABLE memberships(
    member_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id UUID REFERENCES circles(circle_id),
    user_id UUID NOT NULL ,
    payout_position INT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at TIMESTAMP NOT NULL DEFAULT now(),
    UNIQUE (circle_id,user_id)
)
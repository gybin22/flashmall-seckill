local stockKey = KEYS[1]
local userKey = KEYS[2]
local userId = ARGV[1]
local userExpireSeconds = tonumber(ARGV[2])

if redis.call('exists', stockKey) == 0 then
    return 3
end

if redis.call('exists', userKey) == 1 then
    return 2
end

local stock = tonumber(redis.call('get', stockKey))


if stock == nil or stock <= 0 then
    return 1
end

redis.call('decr', stockKey)
redis.call('set', userKey, userId)
redis.call('expire', userKey, userExpireSeconds)
return 0

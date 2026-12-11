package io.github.sanguin3g.gameshop.community;

/** A review's helpful count after the viewer voted or took the vote back. */
public record Helpful(Long reviewId, long count, boolean voted) { }
